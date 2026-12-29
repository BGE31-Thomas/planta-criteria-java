package com.java.planta_criteria.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.java.planta_criteria.auth.PasswordChangedEvent;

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

    @Async("accountMailExecutor")
    @TransactionalEventListener(
        phase = TransactionPhase.AFTER_COMMIT
    )
    public void onPasswordChanged(PasswordChangedEvent event) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo(event.email());

        message.setSubject(
            "Votre mot de passe Planta Criteria a été modifié"
        );

        message.setText(
            """
            Bonjour,

            Le mot de passe de votre compte Planta Criteria a été modifié.

            Par mesure de sécurité, toutes vos sessions précédentes
            ont été invalidées.

            Si vous n'êtes pas à l'origine de cette modification,
            demandez immédiatement une nouvelle réinitialisation
            de votre mot de passe.

            L'équipe Planta Criteria
            """
        );

        mailSender.send(message);
    }

    public void sendSecurityAlertEmail(
        String email,
        String description
    ) {

        SimpleMailMessage message =
            new SimpleMailMessage();

        message.setTo(email);

        message.setSubject(
            "[Planta Criteria] Alerte de sécurité"
        );

        message.setText("""
            Bonjour,

            Un événement de sécurité a été détecté
            sur Planta Criteria.

            Événement :
            %s

            Veuillez consulter les journaux de sécurité
            de l'application pour obtenir davantage
            d'informations.

            Cette notification ne signifie pas
            nécessairement qu'une intrusion a eu lieu.

            L'équipe Planta Criteria
            """.formatted(description));

        mailSender.send(message);
    }
}