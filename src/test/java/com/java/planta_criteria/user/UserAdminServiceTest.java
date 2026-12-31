package com.java.planta_criteria.user;

import com.java.planta_criteria.security.audit.AdminRoleChangedEvent;
import com.java.planta_criteria.security.audit.SecurityAuditService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class UserAdminServiceTest {

    private UserRepository userRepository;

    private SecurityAuditService securityAuditService;

    private ApplicationEventPublisher eventPublisher;

    private UserAdminService service;

    private Users actor;

    private Users target;

    @BeforeEach
    void setUp() {

        userRepository =
            mock(UserRepository.class);

        securityAuditService =
            mock(SecurityAuditService.class);

        eventPublisher =
            mock(ApplicationEventPublisher.class);

        service = new UserAdminService(
            userRepository,
            securityAuditService,
            eventPublisher
        );

        actor = mock(Users.class);
        target = mock(Users.class);

        when(actor.getId()).thenReturn(1);

        when(actor.getRoles())
            .thenReturn(Set.of("SUPER_ADMIN"));

        when(target.getId()).thenReturn(2);

        when(userRepository.findByEmail(
            "admin@example.com"
        )).thenReturn(Optional.of(actor));

        when(userRepository.findByIdForUpdate(2))
            .thenReturn(Optional.of(target));
    }

    @Test
    void attributionRoleAdminDoitPublierEvenement() {

        when(target.getRoles())
            .thenReturn(Set.of("USER"));

        service.updateAdminRole(
            2,
            true,
            "admin@example.com"
        );

        verify(target).setRoles(
            Set.of("ADMIN")
        );

        verify(userRepository).save(target);

        verify(eventPublisher).publishEvent(
            new AdminRoleChangedEvent(
                1,
                2,
                Set.of("USER"),
                Set.of("ADMIN")
            )
        );
    }

    @Test
    void retraitRoleAdminDoitPublierEvenement() {

        when(target.getRoles())
            .thenReturn(Set.of("ADMIN"));

        service.updateAdminRole(
            2,
            false,
            "admin@example.com"
        );

        verify(target).setRoles(
            Set.of("USER")
        );

        verify(userRepository).save(target);

        verify(eventPublisher).publishEvent(
            new AdminRoleChangedEvent(
                1,
                2,
                Set.of("ADMIN"),
                Set.of("USER")
            )
        );
    }

    @Test
    void modificationPropresDroitsDoitEtreRefusee() {

        when(userRepository.findByIdForUpdate(1))
            .thenReturn(Optional.of(actor));

        assertThrows(
            AccessDeniedException.class,
            () -> service.updateAdminRole(
                1,
                false,
                "admin@example.com"
            )
        );

        verify(securityAuditService)
            .adminRoleChangeRejected(
                1,
                1,
                "SELF_ROLE_MODIFICATION"
            );

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void modificationSuperAdminDoitEtreRefusee() {

        when(target.getRoles())
            .thenReturn(Set.of("SUPER_ADMIN"));

        assertThrows(
            AccessDeniedException.class,
            () -> service.updateAdminRole(
                2,
                false,
                "admin@example.com"
            )
        );

        verify(securityAuditService)
            .adminRoleChangeRejected(
                1,
                2,
                "SUPER_ADMIN_PROTECTED"
            );

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void rolesInchangesNeDoiventPasPublierEvenement() {

        when(target.getRoles())
            .thenReturn(Set.of("ADMIN"));

        service.updateAdminRole(
            2,
            true,
            "admin@example.com"
        );

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void adminSimpleNePeutPasModifierRoles() {

        when(actor.getRoles())
            .thenReturn(Set.of("ADMIN"));

        assertThrows(
            AccessDeniedException.class,
            () -> service.updateAdminRole(
                2,
                true,
                "admin@example.com"
            )
        );

        verify(securityAuditService)
            .adminRoleChangeRejected(
                1,
                2,
                "INSUFFICIENT_PRIVILEGES"
            );

        verify(userRepository, never())
            .findByIdForUpdate(anyInt());

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(
            target,
            eventPublisher
        );
    }

    @Test
    void utilisateurInexistantDoitEtreRefuse() {

        when(userRepository.findByIdForUpdate(999))
            .thenReturn(Optional.empty());

        assertThrows(
            ResponseStatusException.class,
            () -> service.updateAdminRole(
                999,
                true,
                "admin@example.com"
            )
        );

        verify(securityAuditService)
            .adminRoleChangeRejected(
                1,
                999,
                "USER_NOT_FOUND"
            );

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void administrateurIntrouvableDoitRetourner401() {

        String email = "admin@example.com";

        when(userRepository.findByEmail(email))
            .thenReturn(Optional.empty());

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> service.updateAdminRole(
                    2,
                    true,
                    email
                )
            );

        assertEquals(
            HttpStatus.UNAUTHORIZED,
            exception.getStatusCode()
        );

        verify(userRepository, never())
            .findByIdForUpdate(anyInt());

        verify(userRepository, never())
            .save(any(Users.class));
    }

    @Test
    void utilisateurIntrouvableDoitRetourner404() {

        String email = "admin@example.com";

        Users actor = mock(Users.class);

        when(actor.getId())
            .thenReturn(1);

        when(actor.getRoles())
            .thenReturn(Set.of("SUPER_ADMIN"));

        when(userRepository.findByEmail(email))
            .thenReturn(Optional.of(actor));

        when(userRepository.findByIdForUpdate(2))
            .thenReturn(Optional.empty());

        ResponseStatusException exception =
            assertThrows(
                ResponseStatusException.class,
                () -> service.updateAdminRole(
                    2,
                    true,
                    email
                )
            );

        assertEquals(
            HttpStatus.NOT_FOUND,
            exception.getStatusCode()
        );

        verify(securityAuditService)
            .adminRoleChangeRejected(
                1,
                2,
                "USER_NOT_FOUND"
            );

        verify(userRepository, never())
            .save(any(Users.class));

        verifyNoInteractions(eventPublisher);
    }
}
