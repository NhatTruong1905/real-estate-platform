package com.ndnt.services.interfaces.auth;

import java.util.Map;

public interface OAuthLoginService {
    Map<String, Object> authenticate(String providerName, String credential);
}
