package com.java.planta_criteria.security.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.java.planta_criteria.security.audit.SecurityAuditService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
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
}
