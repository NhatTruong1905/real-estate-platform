/*
 * Tạm vô hiệu hóa FacebookOAuthProvider tự build — đã chuyển sang ClerkOAuthProvider (/api/auth/clerk).
package com.ndnt.services.impl.auth;

import com.ndnt.controlleradvices.exceptions.InvalidOAuthTokenException;
import com.ndnt.services.interfaces.auth.OAuthIdentityProvider;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;

@Component
public class FacebookOAuthProvider implements OAuthIdentityProvider {
    private final String facebookAppId;
    private final String facebookAppSecret;

    public FacebookOAuthProvider(@Value("${FACEBOOK_APP_ID:}") String facebookAppId,
                                 @Value("${FACEBOOK_APP_SECRET:}") String facebookAppSecret) {
        this.facebookAppId = facebookAppId;
        this.facebookAppSecret = facebookAppSecret;
    }

    @Override
    public String provider() {
        return "facebook";
    }

    @Override
    public VerifiedOAuthProfile verify(String accessToken) throws Exception {
        if (accessToken == null || accessToken.isBlank()) {
            throw new InvalidOAuthTokenException("Token Facebook không hợp lệ");
        }

        String appAccessToken = facebookAppId + "|" + facebookAppSecret;
        String debugUrl = "https://graph.facebook.com/debug_token?input_token=" + accessToken + "&access_token=" + appAccessToken;

        HttpURLConnection conDebug = (HttpURLConnection) URI.create(debugUrl).toURL().openConnection();
        conDebug.setRequestMethod("GET");

        if (conDebug.getResponseCode() != 200) {
            throw new InvalidOAuthTokenException("Lỗi xác minh token với Facebook.");
        }

        String resultDebug = readBody(conDebug);
        JsonObject debugJson = JsonParser.parseString(resultDebug).getAsJsonObject();
        JsonObject dataJson = debugJson.getAsJsonObject("data");

        if (!dataJson.has("app_id") || !dataJson.get("app_id").getAsString().equals(facebookAppId)) {
            throw new InvalidOAuthTokenException("Cảnh báo bảo mật: Token không thuộc về ứng dụng này!");
        }
        if (!dataJson.get("is_valid").getAsBoolean()) {
            throw new InvalidOAuthTokenException("Token Facebook đã hết hạn hoặc bị thu hồi.");
        }

        String fbGraphUrl = "https://graph.facebook.com/me?fields=id,name,email,picture.width(200).height(200)&access_token=" + accessToken;
        HttpURLConnection con = (HttpURLConnection) URI.create(fbGraphUrl).toURL().openConnection();
        con.setRequestMethod("GET");

        if (con.getResponseCode() != 200) {
            throw new InvalidOAuthTokenException("Token Facebook không hợp lệ");
        }

        JsonObject jsonObject = JsonParser.parseString(readBody(con)).getAsJsonObject();
        String facebookId = jsonObject.get("id").getAsString();
        String name = jsonObject.has("name") ? jsonObject.get("name").getAsString() : "fb_" + facebookId;

        String pictureUrl = "https://graph.facebook.com/" + facebookId + "/picture?type=large";
        if (jsonObject.has("picture")) {
            JsonObject pictureObj = jsonObject.getAsJsonObject("picture");
            if (pictureObj.has("data")) {
                JsonObject dataObj = pictureObj.getAsJsonObject("data");
                String rawUrl = dataObj.has("url") ? dataObj.get("url").getAsString() : "";
                if (!rawUrl.isEmpty() && rawUrl.length() <= 250) {
                    pictureUrl = rawUrl;
                }
            }
        }
        String email = jsonObject.has("email") ? jsonObject.get("email").getAsString() : facebookId + "@facebook.com";
        String phoneVal = "fb_" + facebookId;
        if (phoneVal.length() > 20) {
            phoneVal = phoneVal.substring(0, 20);
        }

        return new VerifiedOAuthProfile(
                name,
                email,
                name,
                pictureUrl,
                phoneVal,
                "Đăng nhập Facebook thành công"
        );
    }

    private static String readBody(HttpURLConnection connection) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
            return builder.toString();
        }
    }
}
*/
