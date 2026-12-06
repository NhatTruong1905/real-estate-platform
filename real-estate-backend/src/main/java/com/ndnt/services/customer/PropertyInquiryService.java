package com.ndnt.services.customer;

import com.ndnt.model.dto.InteractionDTO;

public interface PropertyInquiryService {
    record InquiryRequest(String interactionTypeCode, Integer interactionTypeId, String message) {
    }

    InteractionDTO submitInquiry(String buyerUsername, Integer propertyId, InquiryRequest request);
}
