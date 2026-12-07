package com.ndnt.services.interfaces.auth;

public interface OtpService {
    String generateOtp(String key, String targetEmail);

    boolean validateOtp(String key, String otp);

    String getResetToken(String key);

    boolean validateResetToken(String key, String resetToken);

    String getTargetEmail(String key);

    void clear(String key);
}
