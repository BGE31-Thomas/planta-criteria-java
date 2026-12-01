package com.java.planta_criteria.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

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

    public void sendPasswordResetEmail(String email, String token) {

        String link = frontendUrl + "/auth/reset-password?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(email);
        message.setSubject("Réinitialisation de votre mot de passe");

        message.setText(
            "Bonjour,\n\n" +
            "Vous avez demandé la réinitialisation de votre mot de passe.\n\n" +
            "Pour choisir un nouveau mot de passe, cliquez sur le lien suivant :\n\n" +
            link + "\n\n" +
            "Ce lien est valable pendant 30 minutes.\n\n" +
            "Si vous n'êtes pas à l'origine de cette demande, ignorez cet email."
        );

        mailSender.send(message);
    }
}