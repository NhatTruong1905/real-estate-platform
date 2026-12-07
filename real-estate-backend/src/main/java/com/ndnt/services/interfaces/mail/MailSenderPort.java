package com.ndnt.services.interfaces.mail;

public interface MailSenderPort {
    void send(String recipient, String subject, String textBody, String htmlBody, String idempotencyKey);
}
