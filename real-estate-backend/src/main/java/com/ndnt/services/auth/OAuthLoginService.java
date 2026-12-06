package com.ndnt.services.auth;

import java.util.Map;

public interface OAuthLoginService {
    Map<String, Object> authenticate(String providerName, String credential);
}
