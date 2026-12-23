package com.java.planta_criteria.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.java.planta_criteria.email.EmailService;
import com.java.planta_criteria.user.UserRepository;
import com.java.planta_criteria.utils.ResetTokenUtils;

import java.time.LocalDateTime;

@Service
public class PasswordResetRequestService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger(PasswordResetRequestService.class);

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final TransactionTemplate transactionTemplate;

    public PasswordResetRequestService(
        UserRepository userRepository,
        EmailService emailService,
        PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.transactionTemplate =
            new TransactionTemplate(transactionManager);
    }

    @Async("accountMailExecutor")
    public void requestReset(String accountEmail) {

        try {

            ResetMail mail = transactionTemplate.execute(status ->

                userRepository
                    .findByEmailForUpdate(accountEmail)
                    .map(user -> {

                        String token = ResetTokenUtils.generate();

                        user.setResetToken(
                            ResetTokenUtils.hash(token)
                        );

                        user.setResetTokenExpiration(
                            LocalDateTime.now().plusMinutes(30)
                        );

                        userRepository.save(user);

                        return new ResetMail(
                            user.getEmail(),
                            token
                        );
                    })
                    .orElse(null)
            );

            if (mail != null) {

                emailService.sendPasswordResetEmail(
                    mail.email(),
                    mail.token()
                );
            }

        } catch (RuntimeException e) {

            LOGGER.error(
                "Échec du traitement d'une demande de réinitialisation."
            );
        }
    }

    private record ResetMail(
        String email,
        String token
    ) {
        @Override
        public String toString() {
            return "ResetMail[redacted]";
        }
    }
}
