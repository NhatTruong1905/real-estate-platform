package com.ndnt.services.interfaces.customer;

import com.ndnt.model.dto.InteractionDTO;

import java.util.Date;
import java.util.List;

public interface SellerCustomerService {
    record SellerCustomerSummary(
            Integer customerId,
            String customerUsername,
            String customerFullname,
            String customerPhone,
            String customerEmail,
            String customerAvatar,
            Integer propertyId,
            String propertyTitle,
            String latestChannelCode,
            String latestChannelName,
            String latestMessage,
            Integer status,
            int totalActivities,
            Date lastActivityAt
    ) {
    }

    record SellerCustomerPage(
            List<SellerCustomerSummary> content,
            int currentPage,
            int totalItems,
            int totalPages
    ) {
    }

    SellerCustomerPage getCustomersOfSeller(String sellerUsername,
                                            Integer propertyId,
                                            Integer status,
                                            String keyword,
                                            int page,
                                            int limit);

    List<InteractionDTO> getCustomerActivities(String sellerUsername,
                                               Integer customerId,
                                               Integer propertyId);

    void markSupportCompleted(String sellerUsername, List<InteractionDTO> items);
}
