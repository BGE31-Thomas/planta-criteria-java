package com.java.planta_criteria.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.java.planta_criteria.user.Users;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendVerificationEmail(String email, String token) {

        String verificationUrl =
            frontendUrl + "/auth/verify?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(email);
        message.setSubject("Confirmation de votre compte Planta Criteria");

        message.setText(
            "Bonjour,\n\n" +
            "Merci pour votre inscription sur Planta Criteria.\n\n" +
            "Pour activer votre compte, cliquez sur le lien suivant :\n\n" +
            verificationUrl + "\n\n" +
            "Ce lien est valable pendant 24 heures.\n\n" +
            "Si vous n'êtes pas à l'origine de cette inscription, ignorez ce message."
        );

        mailSender.send(message);
    }
}