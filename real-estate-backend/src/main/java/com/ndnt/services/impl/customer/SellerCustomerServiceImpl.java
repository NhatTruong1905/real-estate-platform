package com.ndnt.services.impl.customer;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.converter.InteractionConverter;
import com.ndnt.model.dto.InteractionDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.entity.InteractionEntity;
import com.ndnt.model.entity.PropertyEntity;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.repositories.InteractionRepository;
import com.ndnt.repositories.PropertyRepository;
import com.ndnt.services.interfaces.customer.InteractionService;
import com.ndnt.services.interfaces.customer.SellerCustomerService;
import com.ndnt.services.interfaces.customer.ViewingAppointmentService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SellerCustomerServiceImpl implements SellerCustomerService {
    private final InteractionRepository interactionRepository;
    private final PropertyRepository propertyRepository;
    private final InteractionService interactionService;
    private final InteractionConverter interactionConverter;
    private final UserService userService;
    private final ViewingAppointmentService appointments;

    @Override
    public SellerCustomerPage getCustomersOfSeller(String sellerUsername,
                                                   Integer propertyId,
                                                   Integer status,
                                                   String keyword,
                                                   int page,
                                                   int limit) {
        UserDTO seller = requireUser(sellerUsername);
        List<InteractionEntity> rows = interactionRepository.findDetailedSellerInteractions(seller.getId());

        Map<String, CustomerAccumulator> grouped = new LinkedHashMap<>();
        for (InteractionEntity row : rows) {
            PropertyEntity prop = row.getProperty();
            if (prop == null || prop.getUser() == null || !Objects.equals(prop.getUser().getId(), seller.getId())) {
                continue;
            }
            if (propertyId != null && !Objects.equals(prop.getId(), propertyId)) {
                continue;
            }

            UserEntity customer = resolveCustomer(row, seller.getId());
            if (customer == null || Objects.equals(customer.getId(), seller.getId())) {
                continue;
            }

            String key = customer.getId() + ":" + prop.getId();
            CustomerAccumulator acc = grouped.computeIfAbsent(key, k -> new CustomerAccumulator(customer, prop, row));
            acc.totalActivities++;
        }

        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<SellerCustomerSummary> filtered = grouped.values().stream()
                .map(CustomerAccumulator::toSummary)
                .filter(item -> status == null || Objects.equals(item.status(), status))
                .filter(item -> normalizedKeyword.isEmpty() || matchesKeyword(item, normalizedKeyword))
                .toList();

        int totalItems = filtered.size();
        int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / limit);
        int fromIndex = Math.min((page - 1) * limit, totalItems);
        int toIndex = Math.min(fromIndex + limit, totalItems);

        return new SellerCustomerPage(
                filtered.subList(fromIndex, toIndex),
                page,
                totalItems,
                totalPages
        );
    }

    @Override
    public List<InteractionDTO> getCustomerActivities(String sellerUsername,
                                                      Integer customerId,
                                                      Integer propertyId) {
        UserDTO seller = requireUser(sellerUsername);
        List<InteractionEntity> rows = interactionRepository.findDetailedSellerInteractions(seller.getId());

        return rows.stream()
                .filter(row -> row.getProperty() != null
                        && row.getProperty().getUser() != null
                        && Objects.equals(row.getProperty().getUser().getId(), seller.getId()))
                .filter(row -> propertyId == null || Objects.equals(row.getProperty().getId(), propertyId))
                .filter(row -> {
                    UserEntity customer = resolveCustomer(row, seller.getId());
                    return customer != null && Objects.equals(customer.getId(), customerId);
                })
                .map(this::toDetailedDto)
                .toList();
    }

    @Override
    @Transactional
    public void markSupportCompleted(String sellerUsername, List<InteractionDTO> items) {
        UserDTO seller = requireUser(sellerUsername);
        if (items == null || items.isEmpty()) {
            throw PropertyProblem.invalid("items", "Danh sách tương tác cần hoàn tất không được để trống.");
        }
        for (InteractionDTO item : items) {
            if (item == null || item.getPropertyId() == null || item.getSenderId() == null || item.getSenderId().equals(seller.getId())) {
                throw PropertyProblem.invalid("propertyId", "Thiếu mã bất động sản.");
            }
        }
        for (Integer propertyId : items.stream().map(InteractionDTO::getPropertyId).distinct().sorted().toList()) {
            PropertyEntity property = propertyRepository.findLockedById(propertyId)
                    .orElseThrow(PropertyProblem::missing);
            if (property.getUser() == null || !Objects.equals(property.getUser().getId(), seller.getId())) {
                throw PropertyProblem.forbidden();
            }
        }
        for (InteractionDTO item : items) {
            appointments.completeSupport(sellerUsername, item.getPropertyId(), item.getSenderId());
            item.setReceiverId(seller.getId());
        }
        interactionService.viewingCompleted(items);
    }

    private UserDTO requireUser(String username) {
        if (username == null || username.isBlank()) {
            throw PropertyProblem.forbidden();
        }
        UserDTO user = userService.findByUsername(username);
        if (user == null || user.getId() == null) {
            throw PropertyProblem.forbidden();
        }
        return user;
    }

    private static UserEntity resolveCustomer(InteractionEntity row, Integer sellerId) {
        if (row.getSender() != null && !Objects.equals(row.getSender().getId(), sellerId)) {
            return row.getSender();
        }
        if (row.getReceiver() != null && !Objects.equals(row.getReceiver().getId(), sellerId)) {
            return row.getReceiver();
        }
        return null;
    }

    private static boolean matchesKeyword(SellerCustomerSummary item, String keyword) {
        return contains(item.customerFullname(), keyword)
                || contains(item.customerUsername(), keyword)
                || contains(item.customerPhone(), keyword)
                || contains(item.customerEmail(), keyword)
                || contains(item.propertyTitle(), keyword);
    }

    private static boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private InteractionDTO toDetailedDto(InteractionEntity entity) {
        InteractionDTO dto = interactionConverter.toInteractionDTO(entity);
        dto.setPropertyId(entity.getProperty().getId());
        dto.setPropertyTitle(entity.getProperty().getTitle());
        dto.setSenderId(entity.getSender().getId());
        dto.setSenderUsername(entity.getSender().getUsername());
        dto.setSenderFullname(entity.getSender().getFullname());
        dto.setSenderPhone(entity.getSender().getPhone());
        dto.setSenderEmail(entity.getSender().getEmail());
        dto.setReceiverId(entity.getReceiver().getId());
        dto.setReceiverUsername(entity.getReceiver().getUsername());
        dto.setInteractionTypeId(entity.getInteractionType().getId());
        dto.setInteractionTypeCode(entity.getInteractionType().getCode());
        dto.setInteractionTypeName(entity.getInteractionType().getName());
        return dto;
    }

    private static final class CustomerAccumulator {
        private final UserEntity customer;
        private final PropertyEntity property;
        private final InteractionEntity latestRow;
        private int totalActivities = 0;

        private CustomerAccumulator(UserEntity customer, PropertyEntity property, InteractionEntity latestRow) {
            this.customer = customer;
            this.property = property;
            this.latestRow = latestRow;
        }

        private SellerCustomerSummary toSummary() {
            Date lastAt = latestRow.getModifiedDate() != null ? latestRow.getModifiedDate() : latestRow.getCreatedDate();
            return new SellerCustomerSummary(
                    customer.getId(),
                    customer.getUsername(),
                    customer.getFullname() != null && !customer.getFullname().isBlank()
                            ? customer.getFullname() : customer.getUsername(),
                    customer.getPhone(),
                    customer.getEmail(),
                    customer.getAvatar(),
                    property.getId(),
                    property.getTitle(),
                    latestRow.getInteractionType() != null ? latestRow.getInteractionType().getCode() : null,
                    latestRow.getInteractionType() != null ? latestRow.getInteractionType().getName() : null,
                    latestRow.getMessage(),
                    latestRow.getStatus(),
                    totalActivities,
                    lastAt
            );
        }
    }
}
