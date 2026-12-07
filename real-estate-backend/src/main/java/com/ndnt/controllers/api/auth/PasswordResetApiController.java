package com.ndnt.controllers.api.auth;

import com.ndnt.controlleradvices.exceptions.ApiValidationException;
import com.ndnt.controlleradvices.exceptions.AuthApiException;
import com.ndnt.model.dto.request.ForgotPasswordRequest;
import com.ndnt.model.dto.request.ResetPasswordRequest;
import com.ndnt.model.dto.request.VerifyOtpRequest;
import com.ndnt.model.dto.response.ForgotPasswordResponse;
import com.ndnt.model.entity.UserEntity;
import com.ndnt.services.interfaces.auth.OtpService;
import com.ndnt.services.interfaces.mail.EmailService;
import com.ndnt.services.interfaces.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class PasswordResetApiController {
    private final UserService userService;
    private final EmailService emailService;
    private final OtpService otpService;

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, BindingResult bindingResult) {
        ApiValidationException.checkFieldMap(bindingResult);

        UserEntity user = this.userService.findEntityByIdentifier(request.getIdentifier());
        if (user == null) {
            throw AuthApiException.payload(HttpStatus.NOT_FOUND,
                    Map.of("message", "Không tìm thấy tài khoản với thông tin đã nhập!"),
                    "Không tìm thấy tài khoản với thông tin đã nhập!");
        }

        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw AuthApiException.payload(HttpStatus.CONFLICT, Map.of(
                    "status", "EMAIL_NOT_CONFIGURED",
                    "message", "Tài khoản chưa có email khôi phục. Vui lòng liên hệ bộ phận hỗ trợ."
            ), "EMAIL_NOT_CONFIGURED");
        }
        String targetEmail = user.getEmail().trim();
        String otp = this.otpService.generateOtp(request.getIdentifier(), targetEmail);
        try {
            this.emailService.sendOtpEmail(targetEmail, otp, user.getFullname());
        } catch (IllegalStateException failure) {
            throw AuthApiException.payload(HttpStatus.SERVICE_UNAVAILABLE, Map.of(
                    "status", "EMAIL_UNAVAILABLE",
                    "message", "Chưa thể gửi mã OTP lúc này. Vui lòng thử lại sau."
            ), "EMAIL_UNAVAILABLE");
        }

        ForgotPasswordResponse response = ForgotPasswordResponse.builder()
                .status("OTP_SENT")
                .hasEmail(true)
                .maskedEmail(maskEmail(targetEmail))
                .identifier(request.getIdentifier())
                .message("Mã xác thực OTP đã được gửi đến email " + maskEmail(targetEmail) + ". Vui lòng kiểm tra hộp thư!")
                .build();

        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody VerifyOtpRequest request, BindingResult bindingResult) {
        ApiValidationException.checkFieldMap(bindingResult);

        boolean isValid = this.otpService.validateOtp(request.getIdentifier(), request.getOtp());
        if (!isValid) {
            throw AuthApiException.payload(HttpStatus.BAD_REQUEST, Map.of(
                    "status", "FAIL",
                    "message", "Mã OTP không chính xác hoặc đã hết hạn. Vui lòng thử lại!"
            ), "INVALID_OTP");
        }

        String resetToken = this.otpService.getResetToken(request.getIdentifier());
        Map<String, Object> successResponse = new HashMap<>();
        successResponse.put("status", "SUCCESS");
        successResponse.put("message", "Xác thực mã OTP thành công!");
        successResponse.put("resetToken", resetToken);
        return ResponseEntity.ok(successResponse);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request, BindingResult bindingResult) {
        ApiValidationException.checkFieldMap(bindingResult);

        boolean isTokenValid = this.otpService.validateResetToken(request.getIdentifier(), request.getResetToken());
        if (!isTokenValid) {
            throw AuthApiException.payload(HttpStatus.BAD_REQUEST, Map.of(
                    "status", "FAIL",
                    "message", "Yêu cầu đặt lại mật khẩu không hợp lệ hoặc đã hết hạn. Vui lòng thực hiện lại từ đầu!"
            ), "INVALID_RESET_TOKEN");
        }

        try {
            String emailToUpdate = request.getEmail();
            if (emailToUpdate == null || emailToUpdate.trim().isEmpty()) {
                emailToUpdate = this.otpService.getTargetEmail(request.getIdentifier());
            }

            this.userService.resetPassword(request.getIdentifier(), request.getNewPassword(), emailToUpdate);
            this.otpService.clear(request.getIdentifier());

            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "message", "Đặt lại mật khẩu thành công! Bạn có thể đăng nhập bằng mật khẩu mới ngay bây giờ."
            ));
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception e) {
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("status", "ERROR");
            errorResponse.put("message", e.getMessage());
            throw AuthApiException.payload(HttpStatus.INTERNAL_SERVER_ERROR, errorResponse, e.getMessage());
        }
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int atIndex = email.indexOf("@");
        String name = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        if (name.length() <= 2) {
            return name.charAt(0) + "***" + domain;
        }
        return name.substring(0, 2) + "***" + domain;
    }
}
