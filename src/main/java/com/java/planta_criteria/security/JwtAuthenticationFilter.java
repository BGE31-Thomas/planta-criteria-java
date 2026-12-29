package com.java.planta_criteria.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.java.planta_criteria.security.audit.SecurityAuditService;
import com.java.planta_criteria.security.session.AuthSessionService;

import java.io.IOException;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {

    private final JwtService jwtService;

    private final UserDetailsService userDetailsService;

    private final AuthSessionService authSessionService;

    private final SecurityAuditService securityAuditService;

    public JwtAuthenticationFilter(
        JwtService jwtService,
        UserDetailsService userDetailsService,
        AuthSessionService authSessionService,
        SecurityAuditService securityAuditService
    ) {

        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.authSessionService = authSessionService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {

        String authHeader =
            request.getHeader(HttpHeaders.AUTHORIZATION);

        if (
            authHeader != null
            && authHeader.regionMatches(
                true, 0, "Bearer ", 0, 7
            )
            && SecurityContextHolder
                .getContext()
                .getAuthentication() == null
        ) {

            String token = authHeader.substring(7).trim();

            try {

                Claims claims =
                    jwtService.parseAccessToken(token);

                String email = claims.getSubject();

                UUID sessionId = UUID.fromString(
                    claims.get("sid", String.class)
                );

                if (
                    authSessionService.isActiveForEmail(
                        sessionId,
                        email
                    )
                ) {

                    UserDetails userDetails =
                        userDetailsService.loadUserByUsername(email);

                    if (
                        email.equals(userDetails.getUsername())
                        && userDetails.isEnabled()
                        && userDetails.isAccountNonLocked()
                        && userDetails.isAccountNonExpired()
                        && userDetails.isCredentialsNonExpired()
                    ) {

                        UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                            );

                        authentication.setDetails(
                            new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                        );

                        SecurityContext context =
                            SecurityContextHolder.createEmptyContext();

                        context.setAuthentication(authentication);

                        SecurityContextHolder.setContext(context);
                    }
                }

            } catch (
                JwtException |
                IllegalArgumentException |
                UsernameNotFoundException e
            ) {

                SecurityContextHolder.clearContext();

                if (e instanceof ExpiredJwtException) {

                    securityAuditService.expiredJwt();

                } else {

                   securityAuditService.invalidJwt(
                        e.getClass().getSimpleName(),
                        request.getRemoteAddr()
                    );
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}