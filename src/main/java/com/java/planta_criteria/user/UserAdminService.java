package com.java.planta_criteria.user;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.java.planta_criteria.user.dto.UserAdminDto;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final UserRepository userRepository;

    public UserAdminService(UserRepository userRepository) {
        this.userRepository = userRepository;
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

        Users user = userRepository.findById(id)
            .orElseThrow(() ->
                new EntityNotFoundException("Utilisateur introuvable")
            );

        // Empêcher de modifier ses propres droits
        if (user.getEmail().equals(currentUserEmail)) {
            throw new IllegalStateException(
                "Vous ne pouvez pas modifier vos propres droits."
            );
        }

        Set<String> roles = new HashSet<>(user.getRoles());

        // Protection des super administrateurs
        if (roles.contains("SUPER_ADMIN")) {
            throw new IllegalStateException(
                "Impossible de modifier un super administrateur."
            );
        }

        if (admin) {
            roles.add("ADMIN");
            roles.remove("USER");
        } else {
            roles.remove("ADMIN");
            roles.add("USER");
        }

        user.setRoles(roles);

        userRepository.save(user);
    }
}
