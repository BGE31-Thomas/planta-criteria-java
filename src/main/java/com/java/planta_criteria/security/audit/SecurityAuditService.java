package com.java.planta_criteria.security.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.java.planta_criteria.security.audit.SecurityAlertService.RequestEvent;

@Service
public class SecurityAuditService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger("SECURITY_AUDIT");

    private final SecurityAlertService securityAlertService;

    private final ApplicationEventPublisher eventPublisher;

    public SecurityAuditService(
        SecurityAlertService securityAlertService,
        ApplicationEventPublisher eventPublisher
    ) {
        this.securityAlertService = securityAlertService;
        this.eventPublisher = eventPublisher;
    }

    public void authenticationRequired(String reason) {

        LOGGER.warn(
            "event=AUTHENTICATION_REQUIRED status=401 reason={}",
            reason
        );
    }

    public void accessDenied(String reason) {

        LOGGER.warn(
            "event=ACCESS_DENIED status=403 reason={}",
            reason
        );
    }

    public void invalidJwt(String reason) {

        LOGGER.warn(
            "event=JWT_INVALID reason={}",
            reason
        );
    }

    public void expiredJwt() {

        LOGGER.info(
            "event=JWT_EXPIRED"
        );
    }

    public void rateLimitExceeded(String rule) {

        LOGGER.warn(
            "event=RATE_LIMIT_EXCEEDED status=429 rule={}",
            rule
        );
    }

    public void invalidJwt(
        String reason,
        String ip
    ) {

        invalidJwt(reason);

        securityAlertService.suspiciousRequest(
            RequestEvent.JWT_INVALID,
            ip
        );
    }

    public void accessDenied(
        String reason,
        String ip
    ) {

        accessDenied(reason);

        securityAlertService.suspiciousRequest(
            RequestEvent.ACCESS_DENIED,
            ip
        );
    }

    public void rateLimitExceeded(
        String rule,
        String ip
    ) {

        rateLimitExceeded(rule);

        securityAlertService.suspiciousRequest(
            RequestEvent.RATE_LIMIT_EXCEEDED,
            ip
        );
    }

    @TransactionalEventListener(
        phase = TransactionPhase.AFTER_COMMIT
    )
    public void adminRoleChanged(
        AdminRoleChangedEvent event
    ) {

        LOGGER.warn(
            "event=ADMIN_ROLE_CHANGED "
            + "actorId={} targetId={} "
            + "previousRoles={} newRoles={} "
            + "result=SUCCESS",

            event.actorId(),
            event.targetId(),
            event.previousRoles(),
            event.newRoles()
        );

        boolean wasAdmin =
            event.previousRoles().contains("ADMIN");

        boolean isAdmin =
            event.newRoles().contains("ADMIN");

        if (wasAdmin != isAdmin) {

            eventPublisher.publishEvent(

                isAdmin

                    ? SecurityNotificationEvent.ADMIN_ROLE_GRANTED

                    : SecurityNotificationEvent.ADMIN_ROLE_REVOKED
            );
        }
    }

    public void adminRoleChangeRejected(
        Integer actorId,
        Integer targetId,
        String reason
    ) {

        LOGGER.warn(
            "event=ADMIN_ROLE_CHANGE_REJECTED "
            + "actorId={} targetId={} "
            + "reason={} result=DENIED",

            actorId,
            targetId,
            reason
        );

        if ("SUPER_ADMIN_PROTECTED".equals(reason)) {

            eventPublisher.publishEvent(
                SecurityNotificationEvent.SUPER_ADMIN_PROTECTED
            );
        }
    }
}