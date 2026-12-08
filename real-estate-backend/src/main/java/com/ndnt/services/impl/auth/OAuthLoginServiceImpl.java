package com.ndnt.services.impl.auth;

import com.ndnt.controlleradvices.exceptions.AuthApiException;
import com.ndnt.controlleradvices.exceptions.InvalidOAuthTokenException;
import com.ndnt.model.dto.UserDTO;
import com.ndnt.model.dto.UserInfoDTO;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.services.interfaces.auth.OAuthIdentityProvider;
import com.ndnt.services.interfaces.auth.OAuthLoginService;
import com.ndnt.services.interfaces.user.UserService;
import com.ndnt.utils.JwtUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OAuthLoginServiceImpl implements OAuthLoginService {
    private final Map<String, OAuthIdentityProvider> providers;
    private final UserService userService;
    private final JwtUtils jwtUtils;

    public OAuthLoginServiceImpl(List<OAuthIdentityProvider> providerList,
                                 UserService userService,
                                 JwtUtils jwtUtils) {
        this.providers = providerList.stream()
                .collect(Collectors.toMap(OAuthIdentityProvider::provider, Function.identity()));
        this.userService = userService;
        this.jwtUtils = jwtUtils;
    }

    @Override
    public Map<String, Object> authenticate(String providerName, String credential) {
        OAuthIdentityProvider provider = providers.get(providerName);
        if (provider == null) {
            throw AuthApiException.payload(HttpStatus.BAD_REQUEST,
                    Map.of("status", "FAIL", "message", "Không hỗ trợ phương thức đăng nhập: " + providerName),
                    "Không hỗ trợ phương thức đăng nhập: " + providerName);
        }

        try {
            OAuthIdentityProvider.VerifiedOAuthProfile profile = provider.verify(credential);
            UserDTO existingUser = userService.findByUsername(profile.usernameKey());

            if (existingUser == null && profile.email() != null && !profile.email().isBlank()) {
                UserEntity userByEmail = userService.findEntityByIdentifier(profile.email());
                if (userByEmail != null) {
                    if (userByEmail.getStatus() == null || userByEmail.getStatus() != 1) {
                        throw AuthApiException.payload(HttpStatus.FORBIDDEN,
                                Map.of("status", "FAIL", "message", "Tài khoản của bạn đã bị khóa hoặc vô hiệu hóa."),
                                "Tài khoản của bạn đã bị khóa hoặc vô hiệu hóa.");
                    }
                    existingUser = userService.findByUsername(userByEmail.getUsername());
                }
            }

            if (existingUser == null) {
                UserInfoDTO userDTO = new UserInfoDTO();
                userDTO.setUsername(profile.usernameKey());
                userDTO.setFullname(profile.fullname());
                userDTO.setEmail(profile.email());
                userDTO.setAvatar(profile.avatarUrl());
                userDTO.setPhone(profile.fallbackPhone());
                userDTO.setPassword(UUID.randomUUID().toString());

                userService.createOrUpdateUser(userDTO);
                existingUser = userService.findByUsername(profile.usernameKey());
            }

            String jwtToken = jwtUtils.generateToken(existingUser);
            Map<String, Object> response = new HashMap<>();
            response.put("status", "SUCCESS");
            response.put("message", profile.successMessage());
            response.put("token", jwtToken);
            response.put("user", existingUser);
            return response;
        } catch (InvalidOAuthTokenException | AuthApiException ex) {
            throw ex;
        } catch (Exception ex) {
            Map<String, Object> response = new HashMap<>();
            response.put("status", "ERROR");
            response.put("message", "Lỗi server: " + ex.getMessage());
            throw AuthApiException.payload(HttpStatus.INTERNAL_SERVER_ERROR, response, ex.getMessage());
        }
    }
}
