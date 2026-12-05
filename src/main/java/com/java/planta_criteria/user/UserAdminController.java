package com.java.planta_criteria.user;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.java.planta_criteria.user.dto.UserAdminDto;
import com.java.planta_criteria.user.dto.UserRoleUpdateDto;


@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    /**
     * Liste des utilisateurs.
     */
    @GetMapping
    public List<UserAdminDto> getAllUsers() {
        System.out.println("Récupération de tous les utilisateurs1");
        return userAdminService.getAllUsers();
    }

    /**
     * Modification du rôle administrateur.
     */
    @PutMapping("/{id}/role")
    public ResponseEntity<Void> updateRole(
        @PathVariable Integer id,
        @RequestBody UserRoleUpdateDto dto,
        Authentication authentication
    ) {

        userAdminService.updateAdminRole(
            id,
            dto.admin(),
            authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }

}
