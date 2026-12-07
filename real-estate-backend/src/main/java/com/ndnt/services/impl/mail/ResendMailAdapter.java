package com.ndnt.services.impl.mail;

import com.ndnt.services.interfaces.mail.MailSenderPort;

import com.ndnt.services.impl.mail.ResendMailClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ResendMailAdapter implements MailSenderPort {
    private final ResendMailClient resendMailClient;

    @Override
    public void send(String recipient, String subject, String textBody, String htmlBody, String idempotencyKey) {
        resendMailClient.send(recipient, subject, textBody, htmlBody, idempotencyKey);
    }
}
