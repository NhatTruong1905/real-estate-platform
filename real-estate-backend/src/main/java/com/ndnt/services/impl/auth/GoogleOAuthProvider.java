/*
 * Tạm vô hiệu hóa GoogleOAuthProvider tự build — đã chuyển sang ClerkOAuthProvider (/api/auth/clerk).
package com.ndnt.services.impl.auth;

import com.ndnt.controlleradvices.exceptions.InvalidOAuthTokenException;
import com.ndnt.services.interfaces.auth.OAuthIdentityProvider;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;

@Component
public class GoogleOAuthProvider implements OAuthIdentityProvider {
    private final String googleClientId;

    public GoogleOAuthProvider(@Value("${GOOGLE_CLIENT_ID:}") String googleClientId) {
        this.googleClientId = googleClientId;
    }

    @Override
    public String provider() {
        return "google";
    }

    @Override
    public VerifiedOAuthProfile verify(String idTokenString) throws Exception {
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new InvalidOAuthTokenException("Token Google không hợp lệ");
        }
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), new GsonFactory())
                .setAudience(Collections.singletonList(googleClientId))
                .build();

        GoogleIdToken idToken = verifier.verify(idTokenString);
        if (idToken == null) {
            throw new InvalidOAuthTokenException("Token Google không hợp lệ");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        String email = payload.getEmail();
        String name = (String) payload.get("name");
        String pictureUrl = (String) payload.get("picture");
        String phone = "gg_" + (System.currentTimeMillis() % 100000000000L);

        return new VerifiedOAuthProfile(
                email,
                email,
                name != null ? name : email,
                pictureUrl,
                phone,
                "Đăng nhập Google thành công"
        );
    }
}
*/
