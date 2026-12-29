package com.java.planta_criteria.security.audit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class SecurityAlertService {

    private static final Logger LOGGER =
        LoggerFactory.getLogger("SECURITY_AUDIT");

    private final ApplicationEventPublisher eventPublisher;

    private enum Scope {
        ACCOUNT,
        IP
    }

    public enum RequestEvent {

        JWT_INVALID,
        ACCESS_DENIED,
        RATE_LIMIT_EXCEEDED
    }

    private record AlertKey(
        Scope scope,
        String identity
    ) {}

    private record RequestAlertKey(
        RequestEvent event,
        String ip
    ) {}

    private final Cache<AlertKey, AtomicInteger> counters;

    private final int accountThreshold;
    private final int ipThreshold;
    private final Duration window;
    private final Cache<RequestAlertKey, AtomicInteger> requestCounters;

    private final int requestThreshold;

    private final Duration requestWindow;

    @Autowired
    public SecurityAlertService(

        @Value("${app.security.alert.account-threshold:5}")
        int accountThreshold,

        @Value("${app.security.alert.ip-threshold:15}")
        int ipThreshold,

        @Value("${app.security.alert.window-minutes:10}")
        long windowMinutes,

        @Value("${app.security.alert.request-threshold:10}")
        int requestThreshold,

        @Value("${app.security.alert.request-window-minutes:5}")
        long requestWindowMinutes,

        ApplicationEventPublisher eventPublisher
    ) {
        this(
            accountThreshold,
            ipThreshold,
            Duration.ofMinutes(windowMinutes),
            requestThreshold,
            Duration.ofMinutes(requestWindowMinutes),
            Ticker.systemTicker(),
            eventPublisher
        );
    }

   SecurityAlertService(
            int accountThreshold,
            int ipThreshold,
            Duration window,
            Ticker ticker
        ) {
            this(
                accountThreshold,
                ipThreshold,
                window,
                10,
                Duration.ofMinutes(5),
                ticker
            );
        }

        SecurityAlertService(
        int accountThreshold,
        int ipThreshold,
        Duration window,
        int requestThreshold,
        Duration requestWindow,
        Ticker ticker
    ) {
        this(
            accountThreshold,
            ipThreshold,
            window,
            requestThreshold,
            requestWindow,
            ticker,
            event -> {}
        );
    }

    SecurityAlertService(
        int accountThreshold,
        int ipThreshold,
        Duration window,
        int requestThreshold,
        Duration requestWindow,
        Ticker ticker,
        ApplicationEventPublisher eventPublisher
    ) {

        if (
            accountThreshold < 1
            || ipThreshold < 1
            || requestThreshold < 1
            || window.isNegative()
            || window.isZero()
            || requestWindow.isNegative()
            || requestWindow.isZero()
        ) {
            throw new IllegalArgumentException(
                "Configuration des alertes de sécurité invalide."
            );
        }

        this.eventPublisher = eventPublisher;

        this.accountThreshold = accountThreshold;
        this.ipThreshold = ipThreshold;
        this.window = window;

        this.requestThreshold = requestThreshold;
        this.requestWindow = requestWindow;

        this.counters = Caffeine.newBuilder()
            .maximumSize(50000)
            .expireAfterWrite(window)
            .ticker(ticker)
            .build();

        this.requestCounters = Caffeine.newBuilder()
            .maximumSize(50000)
            .expireAfterWrite(requestWindow)
            .ticker(ticker)
            .build();
    }

    public boolean authenticationFailure(String account) {

        if (
            account == null
            || account.isBlank()
            || account.length() > 320
        ) {
            return false;
        }

        String normalizedAccount = account
            .strip()
            .toLowerCase(Locale.ROOT);

        return recordFailure(
            Scope.ACCOUNT,
            normalizedAccount,
            accountThreshold
        );
    }

    public boolean authenticationFailureIp(String ip) {

        if (
            ip == null
            || ip.isBlank()
            || ip.length() > 64
        ) {
            return false;
        }

        return recordFailure(
            Scope.IP,
            ip,
            ipThreshold
        );
    }

    private boolean recordFailure(
        Scope scope,
        String identity,
        int threshold
    ) {

        AlertKey key = new AlertKey(
            scope,
            identity
        );

        AtomicInteger counter = counters.get(
            key,
            ignored -> new AtomicInteger(0)
        );

        int previous = counter.getAndUpdate(
            value -> value < threshold
                ? value + 1
                : value
        );

        if (previous != threshold - 1) {
            return false;
        }

        LOGGER.warn(
            "event=SECURITY_ALERT "
            + "type=REPEATED_AUTHENTICATION_FAILURE "
            + "scope={} threshold={} windowSeconds={}",
            scope,
            threshold,
            window.toSeconds()
        );

        eventPublisher.publishEvent(

            scope == Scope.ACCOUNT

                ? SecurityNotificationEvent
                    .AUTHENTICATION_FAILURE_ACCOUNT

                : SecurityNotificationEvent
                    .AUTHENTICATION_FAILURE_IP
        );

        return true;
    }

    public boolean suspiciousRequest(
        RequestEvent event,
        String ip
    ) {

        if (
            event == null
            || ip == null
            || ip.isBlank()
            || ip.length() > 64
        ) {
            return false;
        }

        RequestAlertKey key = new RequestAlertKey(
            event,
            ip
        );

        AtomicInteger counter = requestCounters.get(
            key,
            ignored -> new AtomicInteger(0)
        );

        int previous = counter.getAndUpdate(
            value -> value < requestThreshold
                ? value + 1
                : value
        );

        if (previous != requestThreshold - 1) {
            return false;
        }

        LOGGER.warn(
            "event=SECURITY_ALERT "
            + "type=REPEATED_{} "
            + "scope=IP threshold={} windowSeconds={}",
            event,
            requestThreshold,
            requestWindow.toSeconds()
        );

        SecurityNotificationEvent notification =
            switch (event) {

                case JWT_INVALID ->
                    SecurityNotificationEvent.JWT_INVALID;

                case ACCESS_DENIED ->
                    SecurityNotificationEvent.ACCESS_DENIED;

                case RATE_LIMIT_EXCEEDED ->
                    SecurityNotificationEvent.RATE_LIMIT_EXCEEDED;
            };

        eventPublisher.publishEvent(notification);

        return true;
    }
}
