package com.ndnt.services.impl.dashboard;

import com.ndnt.model.dto.response.SellerOverviewDTO;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.model.enums.StatusProperty;
import com.ndnt.repositories.InteractionRepository;
import com.ndnt.repositories.PropertyRepository;
import com.ndnt.services.impl.property.PropertyAccess;
import com.ndnt.services.interfaces.dashboard.SellerOverviewService;
import com.ndnt.services.interfaces.property.PropertyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerOverviewServiceImpl implements SellerOverviewService {
    private final PropertyAccess access;
    private final PropertyRepository properties;
    private final InteractionRepository interactions;
    private final PropertyService propertyService;

    @Override
    public SellerOverviewDTO getOverview() {
        UserEntity seller = access.actor();
        Map<String, Long> counts = new HashMap<>();
        long total = 0;
        for (PropertyRepository.StatusCount row : properties.countOwnedByStatus(seller.getId())) {
            counts.put(row.getStatus(), row.getTotal());
            total += row.getTotal();
        }
        InteractionRepository.SellerCustomerCounts customers = interactions.countSellerCustomerGroups(seller.getId());
        var recentCustomers = interactions.findLatestSellerCustomers(seller.getId(), PageRequest.of(0, 5)).stream().map(row -> {
            UserEntity customer = row.getSender().getId().equals(seller.getId()) ? row.getReceiver() : row.getSender();
            return new SellerOverviewDTO.RecentCustomer(customer.getId(), customer.getUsername(), customer.getFullname(),
                    row.getProperty().getId(), row.getProperty().getTitle(), row.getInteractionType().getName(),
                    row.getStatus(), row.getModifiedDate() == null ? row.getCreatedDate() : row.getModifiedDate());
        }).toList();
        return new SellerOverviewDTO(total,
                counts.getOrDefault(StatusProperty.PUBLISHED.getStatus(), 0L),
                counts.getOrDefault(StatusProperty.PENDING.getStatus(), 0L),
                counts.getOrDefault(StatusProperty.REJECTED.getStatus(), 0L),
                counts.getOrDefault(StatusProperty.DELETED.getStatus(), 0L),
                customers.getTotal(), customers.getWaiting(),
                propertyService.getPropertyOfUser(seller.getId(), PageRequest.of(0, 4)).getContent(), recentCustomers);
    }
}
