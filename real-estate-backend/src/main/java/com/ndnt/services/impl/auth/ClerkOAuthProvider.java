package com.ndnt.services.impl.auth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ndnt.controlleradvices.exceptions.InvalidOAuthTokenException;
import com.ndnt.services.interfaces.auth.OAuthIdentityProvider;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

@Component
public class ClerkOAuthProvider implements OAuthIdentityProvider {
    private static final long JWKS_CACHE_TTL_MS = 10 * 60 * 1000L;
    private static final long CLOCK_SKEW_MS = 30 * 1000L;
    private static final String CLERK_API_BASE = "https://api.clerk.com/v1";

    private final String jwksUrl;
    private final String issuer;
    private final String secretKey;
    private final HttpClient httpClient;

    private volatile JWKSet cachedJwkSet;
    private volatile long jwkSetFetchedAt;

    public ClerkOAuthProvider(
            @Value("${clerk.jwks-url:${CLERK_JWKS_URL:}}") String jwksUrl,
            @Value("${clerk.issuer:${CLERK_ISSUER:}}") String issuer,
            @Value("${clerk.secret-key:${CLERK_SECRET_KEY:}}") String secretKey
    ) {
        this.jwksUrl = jwksUrl != null ? jwksUrl.trim() : "";
        this.issuer = issuer != null ? trimTrailingSlash(issuer.trim()) : "";
        this.secretKey = secretKey != null ? secretKey.trim() : "";
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public String provider() {
        return "clerk";
    }

    @Override
    public VerifiedOAuthProfile verify(String token) throws Exception {
        if (token == null || token.isBlank()) {
            throw new InvalidOAuthTokenException("Token xác thực Clerk không hợp lệ.");
        }

        SignedJWT signedJWT;
        try {
            signedJWT = SignedJWT.parse(token);
        } catch (Exception ex) {
            throw new InvalidOAuthTokenException("Định dạng token Clerk không hợp lệ.");
        }

        if (!JWSAlgorithm.RS256.equals(signedJWT.getHeader().getAlgorithm())) {
            throw new InvalidOAuthTokenException("Thuật toán ký token Clerk không được hỗ trợ.");
        }

        String resolvedJwksUrl = resolveJwksUrl();
        String keyId = signedJWT.getHeader().getKeyID();
        RSAKey rsaKey = resolveSigningKey(resolvedJwksUrl, keyId);
        if (rsaKey == null) {
            throw new InvalidOAuthTokenException("Không tìm thấy khóa công khai phù hợp để xác thực token Clerk.");
        }

        JWSVerifier verifier = new RSASSAVerifier(rsaKey.toRSAPublicKey());
        if (!signedJWT.verify(verifier)) {
            throw new InvalidOAuthTokenException("Chữ ký token Clerk không hợp lệ.");
        }

        JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
        validateClaims(claims);

        String clerkUserId = claims.getSubject();
        if (clerkUserId == null || clerkUserId.isBlank()) {
            throw new InvalidOAuthTokenException("Token Clerk không chứa mã người dùng.");
        }

        return resolveUserProfile(clerkUserId, claims);
    }

    private String resolveJwksUrl() {
        if (!jwksUrl.isEmpty()) {
            return jwksUrl;
        }
        if (!issuer.isEmpty()) {
            return issuer + "/.well-known/jwks.json";
        }
        throw new InvalidOAuthTokenException("Máy chủ chưa cấu hình CLERK_JWKS_URL hoặc CLERK_ISSUER.");
    }

    private void validateClaims(JWTClaimsSet claims) {
        long now = System.currentTimeMillis();
        Date expiration = claims.getExpirationTime();
        if (expiration == null || expiration.getTime() + CLOCK_SKEW_MS < now) {
            throw new InvalidOAuthTokenException("Phiên đăng nhập Clerk đã hết hạn. Vui lòng thử lại.");
        }
        Date notBefore = claims.getNotBeforeTime();
        if (notBefore != null && notBefore.getTime() - CLOCK_SKEW_MS > now) {
            throw new InvalidOAuthTokenException("Token Clerk chưa có hiệu lực.");
        }
        if (!issuer.isEmpty()) {
            String tokenIssuer = claims.getIssuer() != null ? trimTrailingSlash(claims.getIssuer().trim()) : "";
            if (!issuer.equals(tokenIssuer)) {
                throw new InvalidOAuthTokenException("Nguồn phát hành token Clerk không khớp với cấu hình hệ thống.");
            }
        }
    }

    private RSAKey resolveSigningKey(String resolvedJwksUrl, String keyId) throws Exception {
        JWKSet jwkSet = getJwkSet(resolvedJwksUrl, false);
        RSAKey match = findRsaKey(jwkSet, keyId);
        if (match != null) {
            return match;
        }
        jwkSet = getJwkSet(resolvedJwksUrl, true);
        return findRsaKey(jwkSet, keyId);
    }

    private synchronized JWKSet getJwkSet(String resolvedJwksUrl, boolean forceRefresh) throws Exception {
        long now = System.currentTimeMillis();
        if (!forceRefresh && cachedJwkSet != null && (now - jwkSetFetchedAt) < JWKS_CACHE_TTL_MS) {
            return cachedJwkSet;
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(resolvedJwksUrl))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new InvalidOAuthTokenException("Không thể tải khóa công khai JWKS từ Clerk (HTTP " + response.statusCode() + ").");
        }
        cachedJwkSet = JWKSet.parse(response.body());
        jwkSetFetchedAt = now;
        return cachedJwkSet;
    }

    private static RSAKey findRsaKey(JWKSet jwkSet, String keyId) {
        if (jwkSet == null) {
            return null;
        }
        if (keyId != null && !keyId.isBlank()) {
            JWK jwk = jwkSet.getKeyByKeyId(keyId);
            return (jwk instanceof RSAKey rsaKey) ? rsaKey : null;
        }
        for (JWK jwk : jwkSet.getKeys()) {
            if (jwk instanceof RSAKey rsaKey) {
                return rsaKey;
            }
        }
        return null;
    }

    private VerifiedOAuthProfile resolveUserProfile(String clerkUserId, JWTClaimsSet claims) throws Exception {
        if (!secretKey.isEmpty()) {
            return fetchProfileFromClerkApi(clerkUserId);
        }
        String email = claims.getStringClaim("email");
        String name = claims.getStringClaim("name");
        String picture = claims.getStringClaim("picture");
        if (email == null || email.isBlank()) {
            throw new InvalidOAuthTokenException("Máy chủ chưa cấu hình CLERK_SECRET_KEY để lấy thông tin người dùng từ Clerk.");
        }
        return buildProfile(clerkUserId, email, name, picture, null);
    }

    private VerifiedOAuthProfile fetchProfileFromClerkApi(String clerkUserId) throws Exception {
        String encodedId = URLEncoder.encode(clerkUserId, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(CLERK_API_BASE + "/users/" + encodedId))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + secretKey)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new InvalidOAuthTokenException("Không thể lấy hồ sơ người dùng từ Clerk (HTTP " + response.statusCode() + ").");
        }

        JsonObject userJson = JsonParser.parseString(response.body()).getAsJsonObject();
        String email = extractPrimaryEmail(userJson);
        String fullname = extractFullname(userJson, email, clerkUserId);
        String avatarUrl = getOptionalString(userJson, "image_url");
        String providerLabel = extractProviderLabel(userJson);

        return buildProfile(clerkUserId, email, fullname, avatarUrl, providerLabel);
    }

    private VerifiedOAuthProfile buildProfile(String clerkUserId,
                                              String email,
                                              String fullname,
                                              String avatarUrl,
                                              String providerLabel) {
        String resolvedEmail = (email != null && !email.isBlank())
                ? email.trim().toLowerCase()
                : clerkUserId + "@clerk.local";
        String resolvedName = (fullname != null && !fullname.isBlank()) ? fullname.trim() : resolvedEmail;
        String resolvedAvatar = (avatarUrl != null && !avatarUrl.isBlank() && avatarUrl.length() <= 2000) ? avatarUrl.trim() : null;
        String fallbackPhone = buildFallbackPhone(clerkUserId);
        String successMessage = providerLabel != null
                ? "Đăng nhập " + providerLabel + " thành công"
                : "Đăng nhập thành công";

        return new VerifiedOAuthProfile(
                resolvedEmail,
                resolvedEmail,
                resolvedName,
                resolvedAvatar,
                fallbackPhone,
                successMessage
        );
    }

    private static String extractPrimaryEmail(JsonObject userJson) {
        String primaryId = getOptionalString(userJson, "primary_email_address_id");
        if (userJson.has("email_addresses") && userJson.get("email_addresses").isJsonArray()) {
            JsonArray emails = userJson.getAsJsonArray("email_addresses");
            String firstEmail = null;
            for (JsonElement element : emails) {
                if (!element.isJsonObject()) continue;
                JsonObject emailObj = element.getAsJsonObject();
                String address = getOptionalString(emailObj, "email_address");
                if (address == null || address.isBlank()) continue;
                if (firstEmail == null) firstEmail = address;
                String id = getOptionalString(emailObj, "id");
                if (primaryId != null && primaryId.equals(id)) {
                    return address;
                }
            }
            if (firstEmail != null) return firstEmail;
        }
        return null;
    }

    private static String extractFullname(JsonObject userJson, String email, String clerkUserId) {
        String first = getOptionalString(userJson, "first_name");
        String last = getOptionalString(userJson, "last_name");
        String combined = ((first != null ? first.trim() : "") + " " + (last != null ? last.trim() : "")).trim();
        if (!combined.isEmpty()) return combined;

        String username = getOptionalString(userJson, "username");
        if (username != null && !username.isBlank()) return username.trim();

        return (email != null && !email.isBlank()) ? email : clerkUserId;
    }

    private static String extractProviderLabel(JsonObject userJson) {
        if (!userJson.has("external_accounts") || !userJson.get("external_accounts").isJsonArray()) {
            return null;
        }
        JsonArray accounts = userJson.getAsJsonArray("external_accounts");
        for (JsonElement element : accounts) {
            if (!element.isJsonObject()) continue;
            String provider = getOptionalString(element.getAsJsonObject(), "provider");
            if (provider == null) continue;
            if (provider.contains("google")) return "Google";
            if (provider.contains("facebook")) return "Facebook";
        }
        return null;
    }

    private static String buildFallbackPhone(String clerkUserId) {
        String normalized = clerkUserId.replaceAll("[^a-zA-Z0-9]", "");
        String raw = "ck_" + normalized;
        return raw.length() > 20 ? raw.substring(0, 20) : raw;
    }

    private static String getOptionalString(JsonObject json, String key) {
        if (json == null || !json.has(key) || json.get(key).isJsonNull()) {
            return null;
        }
        return json.get(key).getAsString();
    }

    private static String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
