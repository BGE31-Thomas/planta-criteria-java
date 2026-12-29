package com.java.planta_criteria.security.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

@Component
public class SecurityEventListener {

    private static final Logger LOGGER =
        LoggerFactory.getLogger("SECURITY_AUDIT");

    @EventListener
    public void onAuthenticationSuccess(
        AuthenticationSuccessEvent event
    ) {

        LOGGER.info(
            "event=AUTHENTICATION_SUCCESS"
        );
    }

    @EventListener
    public void onAuthenticationFailure(
        AbstractAuthenticationFailureEvent event
    ) {

        LOGGER.warn(
            "event=AUTHENTICATION_FAILURE reason={}",
            event.getException().getClass().getSimpleName()
        );
    }

}
