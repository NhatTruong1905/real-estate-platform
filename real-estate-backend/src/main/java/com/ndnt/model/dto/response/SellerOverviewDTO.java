package com.ndnt.model.dto.response;

import com.ndnt.model.dto.PropertyDTO;
import java.util.Date;
import java.util.List;

public record SellerOverviewDTO(
        long totalProperties,
        long publishedProperties,
        long pendingProperties,
        long rejectedProperties,
        long deletedProperties,
        long totalCustomers,
        long waitingCustomers,
        List<PropertyDTO> recentProperties,
        List<RecentCustomer> recentCustomers
) {
    public record RecentCustomer(Integer customerId, String customerUsername, String customerFullname,
                                 Integer propertyId, String propertyTitle, String latestChannelName,
                                 Integer status, Date lastActivityAt) {}
}
