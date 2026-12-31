package com.java.planta_criteria.user;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.java.planta_criteria.security.audit.AdminRoleChangedEvent;
import com.java.planta_criteria.security.audit.SecurityAuditService;
import com.java.planta_criteria.user.dto.UserAdminDto;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class UserAdminService {

    private final UserRepository userRepository;

    private final SecurityAuditService securityAuditService;

    private final ApplicationEventPublisher eventPublisher;

    public UserAdminService(
        UserRepository userRepository,
        SecurityAuditService securityAuditService,
        ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.securityAuditService = securityAuditService;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Liste de tous les utilisateurs.
     */
    @Transactional(readOnly = true)
    public List<UserAdminDto> getAllUsers() {
        return userRepository.findAll()
            .stream()
            .map(user -> new UserAdminDto(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRoles().contains("ADMIN")
                    || user.getRoles().contains("SUPER_ADMIN"),
                user.getRoles().contains("SUPER_ADMIN"),
                user.getNom()
            ))
            .toList();
    }

    /**
     * Attribution ou retrait du rôle ADMIN.
     */
    @Transactional
    public void updateAdminRole(
        Integer id,
        boolean admin,
        String currentUserEmail
    ) {

        // Identifier l'administrateur à l'origine de l'action
        Users actor = userRepository
            .findByEmail(currentUserEmail)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentification requise ou session invalide."
                )
            );

        Integer actorId = actor.getId();

        if (!actor.getRoles().contains("SUPER_ADMIN")) {

            securityAuditService.adminRoleChangeRejected(
                actorId,
                id,
                "INSUFFICIENT_PRIVILEGES"
            );

            throw new AccessDeniedException(
                "Action non autorisée."
            );
        }

        // Identifier l'utilisateur concerné
        Users user = userRepository.findByIdForUpdate(id)
            .orElseThrow(() -> {

                securityAuditService.adminRoleChangeRejected(
                    actorId,
                    id,
                    "USER_NOT_FOUND"
                );

                return new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Utilisateur introuvable."
                );
            });

        // Empêcher de modifier ses propres droits
        if (actorId.equals(user.getId())) {

            securityAuditService.adminRoleChangeRejected(
                actorId,
                id,
                "SELF_ROLE_MODIFICATION"
            );

            throw new AccessDeniedException(
                "Vous ne pouvez pas modifier vos propres droits."
            );
        }

        // Conserver les anciens rôles
        Set<String> previousRoles =
            new HashSet<>(user.getRoles());

        Set<String> roles =
            new HashSet<>(previousRoles);

        // Protection des super administrateurs
        if (roles.contains("SUPER_ADMIN")) {

            securityAuditService.adminRoleChangeRejected(
                actorId,
                id,
                "SUPER_ADMIN_PROTECTED"
            );

            throw new AccessDeniedException(
                "Impossible de modifier un super administrateur."
            );
        }

        // Attribution ou retrait du rôle ADMIN
        if (admin) {

            roles.add("ADMIN");
            roles.remove("USER");

        } else {

            roles.remove("ADMIN");
            roles.add("USER");
        }

        // Ne rien modifier si les rôles sont identiques
        if (previousRoles.equals(roles)) {
            return;
        }

        user.setRoles(roles);

        userRepository.save(user);

        // Publication de l'événement
        eventPublisher.publishEvent(
            new AdminRoleChangedEvent(
                actorId,
                user.getId(),
                previousRoles,
                roles
            )
        );
    }
}
