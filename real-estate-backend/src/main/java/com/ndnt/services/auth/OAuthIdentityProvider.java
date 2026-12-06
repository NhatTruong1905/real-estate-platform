package com.ndnt.services.auth;

public interface OAuthIdentityProvider {
    String provider();

    VerifiedOAuthProfile verify(String credential) throws Exception;

    record VerifiedOAuthProfile(
            String usernameKey,
            String email,
            String fullname,
            String avatarUrl,
            String fallbackPhone,
            String successMessage
    ) {
    }
}
