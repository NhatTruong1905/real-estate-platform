package com.ndnt.services.property;

import com.ndnt.model.dto.AddressParseResult;

public interface AddressParseService {
    AddressParseResult parseAddress(String rawAddress);
}
