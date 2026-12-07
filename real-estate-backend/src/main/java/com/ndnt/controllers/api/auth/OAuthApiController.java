package com.ndnt.controllers.api.auth;

import com.ndnt.services.interfaces.auth.OAuthLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class OAuthApiController {
    private final OAuthLoginService oauthLoginService;

    @PostMapping("/google")
    public ResponseEntity<Map<String, Object>> loginWithGoogle(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(oauthLoginService.authenticate("google", body.get("idToken")));
    }

    @PostMapping("/facebook")
    public ResponseEntity<Map<String, Object>> loginWithFacebook(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(oauthLoginService.authenticate("facebook", body.get("accessToken")));
    }
}
