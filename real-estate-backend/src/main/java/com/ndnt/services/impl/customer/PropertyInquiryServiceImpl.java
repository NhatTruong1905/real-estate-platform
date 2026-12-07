package com.ndnt.services.impl.customer;

import com.ndnt.controlleradvices.exceptions.PropertyProblem;
import com.ndnt.model.dto.InteractionDTO;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.entity.PropertyEntity;
import com.ndnt.repositories.PropertyRepository;
import com.ndnt.services.interfaces.customer.InteractionService;
import com.ndnt.services.interfaces.customer.PropertyInquiryService;
import com.ndnt.services.interfaces.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@Transactional
@RequiredArgsConstructor
public class PropertyInquiryServiceImpl implements PropertyInquiryService {
    private final PropertyRepository propertyRepository;
    private final InteractionService interactionService;
    private final UserService userService;

    @Override
    public InteractionDTO submitInquiry(String buyerUsername, Integer propertyId, InquiryRequest request) {
        if (buyerUsername == null || buyerUsername.isBlank()) {
            throw PropertyProblem.forbidden();
        }
        UserDTO buyer = userService.findByUsername(buyerUsername);
        if (buyer == null || buyer.getId() == null) {
            throw PropertyProblem.forbidden();
        }
        PropertyEntity property = propertyRepository.findById(propertyId)
                .orElseThrow(PropertyProblem::missing);
        if (property.getUser() == null || property.getUser().getId() == null) {
            throw PropertyProblem.missing();
        }
        if (Objects.equals(property.getUser().getId(), buyer.getId())) {
            throw PropertyProblem.invalid("propertyId", "Bạn không thể tự gửi liên hệ cho tin đăng của chính mình.");
        }

        InteractionDTO dto = new InteractionDTO();
        dto.setPropertyId(property.getId());
        dto.setSenderId(buyer.getId());
        dto.setReceiverId(property.getUser().getId());
        dto.setInteractionTypeCode(request != null && request.interactionTypeCode() != null && !request.interactionTypeCode().isBlank()
                ? request.interactionTypeCode().trim().toUpperCase()
                : "CALL");
        dto.setInteractionTypeId(request != null ? request.interactionTypeId() : null);
        dto.setMessage(request != null ? request.message() : null);
        dto.setStatus(1);

        interactionService.createOrUpdateInteraction(dto);
        return dto;
    }
}
