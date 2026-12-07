package com.ndnt.services.interfaces.mail;

public interface EmailService {
    void sendOtpEmail(String toEmail, String otp, String recipientName);
}
