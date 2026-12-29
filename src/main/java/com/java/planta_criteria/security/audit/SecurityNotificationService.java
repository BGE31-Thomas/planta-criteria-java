package com.java.planta_criteria.security.audit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import com.java.planta_criteria.email.EmailService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.Duration;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Service
public class SecurityNotificationService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger("SECURITY_AUDIT");

    private final EmailService emailService;

    private final Executor executor;

    private final boolean enabled;

    private final String recipient;

    private final Cache<SecurityNotificationEvent, Boolean>
        cooldown;

    public SecurityNotificationService(

        EmailService emailService,

        @Qualifier("securityMailExecutor")
        Executor executor,

        @Value("${app.security.notification.enabled:false}")
        boolean enabled,

        @Value("${app.security.notification.recipient:}")
        String recipient,

        @Value("${app.security.notification.cooldown-minutes:15}")
        long cooldownMinutes
    ) {

        if (cooldownMinutes < 1) {

            throw new IllegalArgumentException(
                "Délai de notification invalide."
            );
        }

        if (enabled && recipient.isBlank()) {

            throw new IllegalArgumentException(
                "Le destinataire des alertes est obligatoire."
            );
        }

        this.emailService = emailService;
        this.executor = executor;
        this.enabled = enabled;
        this.recipient = recipient;

        this.cooldown = Caffeine.newBuilder()
            .maximumSize(
                SecurityNotificationEvent.values().length
            )
            .expireAfterWrite(
                Duration.ofMinutes(cooldownMinutes)
            )
            .build();
    }

    @EventListener
    public void onSecurityNotification(
        SecurityNotificationEvent event
    ) {

        if (!enabled) {
            return;
        }

        Boolean previous = cooldown.asMap()
            .putIfAbsent(event, Boolean.TRUE);

        if (previous != null) {
            return;
        }

        try {

            executor.execute(
                () -> sendNotification(event)
            );

        } catch (RejectedExecutionException exception) {

            LOGGER.warn(
                "event=SECURITY_NOTIFICATION_REJECTED "
                + "type={} reason=QUEUE_FULL_OR_UNAVAILABLE",
                event
            );
        }
    }

    private void sendNotification(
        SecurityNotificationEvent event
    ) {

        try {

            emailService.sendSecurityAlertEmail(
                recipient,
                event.description()
            );

            LOGGER.info(
                "event=SECURITY_NOTIFICATION_SENT type={}",
                event
            );

        } catch (RuntimeException exception) {

            LOGGER.error(
                "event=SECURITY_NOTIFICATION_FAILED "
                + "type={} reason={}",

                event,
                exception.getClass().getSimpleName()
            );
        }
    }
}