package com.java.planta_criteria.security.audit;

public enum SecurityNotificationEvent {

    AUTHENTICATION_FAILURE_ACCOUNT(
        "Échecs répétés d'authentification pour un compte."
    ),

    AUTHENTICATION_FAILURE_IP(
        "Échecs répétés d'authentification depuis une adresse IP."
    ),

    JWT_INVALID(
        "Détection répétée de JWT invalides."
    ),

    ACCESS_DENIED(
        "Détection répétée de tentatives d'accès interdites."
    ),

    RATE_LIMIT_EXCEEDED(
        "Dépassements répétés des limites de requêtes."
    ),

    ADMIN_ROLE_GRANTED(
        "Attribution du rôle administrateur."
    ),

    ADMIN_ROLE_REVOKED(
        "Retrait du rôle administrateur."
    ),

    SUPER_ADMIN_PROTECTED(
        "Tentative de modification des droits d'un super administrateur."
    );

    private final String description;

    SecurityNotificationEvent(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
