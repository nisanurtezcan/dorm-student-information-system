package com.dorm.informationsystem.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String from;

    public void sendInvitation(String to, String firstName, String link, long validDays) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(to);
        msg.setSubject("Your dorm account is ready: set your password");
        msg.setText("""
                Hello %s,

                The dorm manager has just added you to the Dorm Management System.

                Click the link below to set your password and log in:
                %s

                This link is valid for %d days and can be used only once.
                If you were not expecting this email, you can safely ignore it.
                """.formatted(firstName, link, validDays));
        mailSender.send(msg);
    }
}