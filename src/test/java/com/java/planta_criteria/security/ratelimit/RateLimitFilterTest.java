package com.java.planta_criteria.security.ratelimit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.java.planta_criteria.security.audit.SecurityAuditService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;

class RateLimitFilterTest {

    private final SecurityAuditService securityAuditService = mock(SecurityAuditService.class);

    @Test
    void sixiemeRequeteDoitRetourner429()
        throws Exception {

        RateLimitService service =
            new RateLimitService();

        RateLimitFilter filter = new RateLimitFilter(
            service,
            securityAuditService
        );

        for (int i = 0; i < 6; i++) {

            MockHttpServletRequest request =
                new MockHttpServletRequest(
                    "POST",
                    "/api/auth/login"
                );

            request.setRemoteAddr("127.0.0.1");

            MockHttpServletResponse response =
                new MockHttpServletResponse();

            MockFilterChain chain =
                new MockFilterChain();

            filter.doFilter(
                request,
                response,
                chain
            );


            if (i < 5) {

                assertEquals(200, response.getStatus());

                assertNotNull(chain.getRequest());

            } else {

                assertEquals(429, response.getStatus());

                verify(securityAuditService)
                    .rateLimitExceeded(
                        eq("LOGIN_IP"),
                        anyString()
                    );

                assertNotNull(
                    response.getHeader("Retry-After")
                );

                assertNull(chain.getRequest());
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "POST, /api/auth/login,           LOGIN_IP",
        "POST, /api/auth/register,        REGISTER_IP",
        "POST, /api/auth/forgot-password, FORGOT_IP",
        "POST, /api/auth/reset-password,  RESET_IP",
        "GET,  /api/auth/verify,          VERIFY_IP",
        "POST, /api/auth/refresh,         REFRESH_IP",
        "POST, /api/auth/logout,          LOGOUT_IP"
    })
    void routeAuthentificationDoitAppliquerLimiteSpecifique(
        String method,
        String path,
        RateLimitService.Rule rule
    ) throws Exception {

        String ip = "127.0.0.1";

        RateLimitService service =
            mock(RateLimitService.class);

        SecurityAuditService auditService =
            mock(SecurityAuditService.class);

        RateLimitFilter filter =
            new RateLimitFilter(
                service,
                auditService
            );

        // Autoriser la limite générale, mais simuler
        // le dépassement de la limite spécifique.

        when(service.consume(
            RateLimitService.Rule.API_IP,
            ip
        )).thenReturn(0L);

        when(service.consume(rule, ip))
            .thenReturn(30L);

        MockHttpServletRequest request =
            new MockHttpServletRequest(method, path);

        request.setRemoteAddr(ip);

        MockHttpServletResponse response =
            new MockHttpServletResponse();

        MockFilterChain chain =
            new MockFilterChain();

        filter.doFilter(
            request,
            response,
            chain
        );

        assertEquals(429, response.getStatus());

        assertEquals(
            "30",
            response.getHeader("Retry-After")
        );

        assertNull(chain.getRequest());

        verify(service).consume(
            RateLimitService.Rule.API_IP,
            ip
        );

        verify(service).consume(rule, ip);

        verify(auditService).rateLimitExceeded(
            rule.name(),
            ip
        );
    }
}
