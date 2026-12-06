package com.ndnt.services.mail;

public interface EmailService {
    void sendOtpEmail(String toEmail, String otp, String recipientName);
}
