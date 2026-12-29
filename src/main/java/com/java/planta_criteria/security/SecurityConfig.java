package com.java.planta_criteria.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.authentication.ProviderManager;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.cors.CorsConfigurationSource;

import com.java.planta_criteria.user.CustomUserDetailsService;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import com.java.planta_criteria.security.audit.SecurityAuditService;
import com.java.planta_criteria.security.ratelimit.RateLimitFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;

    public SecurityConfig(
        JwtAuthenticationFilter jwtAuthenticationFilter,
        CustomUserDetailsService userDetailsService
    ) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Provider utilisé pour l'authentification email / mot de passe.
     */
    @Bean
    AuthenticationProvider authenticationProvider(
        PasswordEncoder passwordEncoder
    ) {

        DaoAuthenticationProvider provider =
            new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    /**
     * Gestionnaire d'authentification.
     */
    @Bean
    public AuthenticationManager authenticationManager(
        AuthenticationProvider authenticationProvider,
        AuthenticationEventPublisher eventPublisher
    ) {
        ProviderManager providerManager =
            new ProviderManager(authenticationProvider);

        providerManager.setAuthenticationEventPublisher(
            eventPublisher
        );

        return providerManager;
    }

    /**
     * Configuration de la sécurité HTTP.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtAuthenticationFilter jwtAuthenticationFilter,
        RateLimitFilter rateLimitFilter,
        @Qualifier("corsConfigurationSource")
        CorsConfigurationSource corsConfigurationSource,
        CookieCsrfTokenRepository csrfTokenRepository,
        SecurityAuditService securityAuditService
        
    ) throws Exception {

        http

            // Configuration CORS
            .cors(cors -> cors.configurationSource(
                corsConfigurationSource
            ))

            // API utilisant uniquement des JWT Bearer
            .csrf(csrf -> csrf

            .csrfTokenRepository(csrfTokenRepository)

            .csrfTokenRequestHandler(
                new SpaCsrfTokenRequestHandler()
            )

            .requireCsrfProtectionMatcher(
                new OrRequestMatcher(

                    PathPatternRequestMatcher.withDefaults()
                        .matcher(
                            HttpMethod.POST,
                            "/api/auth/login"
                        ),

                    PathPatternRequestMatcher.withDefaults()
                        .matcher(
                            HttpMethod.POST,
                            "/api/auth/refresh"
                        ),

                    PathPatternRequestMatcher.withDefaults()
                        .matcher(
                            HttpMethod.POST,
                            "/api/auth/logout"
                        )
                )
            )
        )

            // Désactivation des autres méthodes
            // d'authentification HTTP
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .logout(logout -> logout.disable())

            // Pas de sauvegarde des requêtes en session
            .requestCache(cache -> cache.disable())

            // Absence de session serveur
            .sessionManagement(session -> session
                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            // Gestion des erreurs
            // Gestion des erreurs
            .exceptionHandling(exception -> exception

                .authenticationEntryPoint(
                    (request, response, authException) -> {

                        securityAuditService.authenticationRequired(
                            authException.getClass().getSimpleName()
                        );

                        response.setStatus(
                            HttpServletResponse.SC_UNAUTHORIZED
                        );

                        response.setContentType(
                            "application/json;charset=UTF-8"
                        );

                        response.setHeader(
                            HttpHeaders.WWW_AUTHENTICATE,
                            "Bearer"
                        );

                        response.getWriter().write("""
                            {
                                "status": 401,
                                "message": "Authentification requise ou session invalide."
                            }
                            """);
                    }
                )

                .accessDeniedHandler(
                    (request, response, accessDeniedException) -> {

                        securityAuditService.accessDenied(
                            accessDeniedException
                                .getClass()
                                .getSimpleName(),

                            request.getRemoteAddr()
                        );

                        response.setStatus(
                            HttpServletResponse.SC_FORBIDDEN
                        );

                        response.setContentType(
                            "application/json;charset=UTF-8"
                        );

                        response.getWriter().write("""
                            {
                                "status": 403,
                                "message": "Accès non autorisé."
                            }
                            """);
                    }
                )
            )

            // Autorisations
            .authorizeHttpRequests(auth -> auth

                // Gestion interne des erreurs Spring Boot
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()

                // Interdiction de l'ancien accès aux images
                .requestMatchers("/uploads/**")
                    .denyAll()

                // Authentification publique
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/forgot-password",
                    "/api/auth/reset-password"
                ).permitAll()

                // Vérification du compte
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/verify"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/csrf"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/refresh",
                    "/api/auth/logout"
                ).permitAll()

                // Autres routes d'authentification interdites
                .requestMatchers("/api/auth/**")
                    .denyAll()

                // Administration
                .requestMatchers("/api/admin/**")
                    .hasRole("SUPER_ADMIN")

                // Fonctionnalités de Planta-criteria
                .requestMatchers(
                    "/api/plants/**",
                    "/api/series/**",
                    "/api/observations/**",
                    "/api/observationsCritere/**",
                    "/api/criteres/**",
                    "/api/images/**",
                    "/api/sources/**",
                    "/api/statuts/**"
                ).hasRole("USER")

                // Toute autre route est interdite
                .anyRequest()
                    .denyAll()
            )

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            )

            .addFilterAfter(
                rateLimitFilter,
                JwtAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter>
            jwtFilterRegistration(
                JwtAuthenticationFilter filter
            ) {

        FilterRegistrationBean<JwtAuthenticationFilter>
            registration = new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public FilterRegistrationBean<RateLimitFilter>
            rateLimitFilterRegistration(
                RateLimitFilter filter
            ) {

        FilterRegistrationBean<RateLimitFilter>
            registration = new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(

        @Value("${app.auth.cookie-secure:true}")
        boolean secure

    ) {

        CookieCsrfTokenRepository repository =
            CookieCsrfTokenRepository.withHttpOnlyFalse();

        repository.setCookiePath("/");

        repository.setCookieCustomizer(cookie -> cookie
            .secure(secure)
            .sameSite("Strict")
        );

        return repository;
    }

 
}