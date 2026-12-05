package com.java.planta_criteria.user;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.java.planta_criteria.serie.Serie;


@Entity
@Table(
    name = "users",
    uniqueConstraints = @UniqueConstraint(
        name = "UNIQ_IDENTIFIER_EMAIL",
        columnNames = "email"
    )
)
public class Users implements UserDetails{

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Integer id;

    @Column(nullable = false, unique = true, length = 180)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private boolean isVerified = false;

    @Column(name = "reset_token")
    private String resetToken;

    @Column(name = "reset_token_expiration")
    private LocalDateTime resetTokenExpiration;

    @Column(unique = true)
    private String verificationToken;

    private LocalDateTime verificationTokenExpiration;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "roles", columnDefinition = "json")
    private Set<String> roles = new HashSet<>();


    @OneToMany(
        mappedBy = "user",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private List<Serie> series = new ArrayList<>();


    public List<Serie> getSeries() {
        return series;
    }

    public void addSerie(Serie serie) {
        series.add(serie);
        serie.setUser(this);
    }

    public void removeSerie(Serie serie) {
        series.remove(serie);
        serie.setUser(null);
    }

    public Users() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getUsername() {
        return email;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public boolean isVerified() {
        return isVerified;
    }

    public void setVerified(boolean verified) {
        isVerified = verified;
    }

    public String getResetToken() {
        return resetToken;
    }

    public void setResetToken(String resetToken) {
        this.resetToken = resetToken;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles;
    }

    public String getNom(){
        return username;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {

        
        Set<String> authorities = new HashSet<>();
        System.out.println("Utilisateur : " + email);
        System.out.println("Rôles en base : " + roles);
        System.out.println("Authorities : " + authorities);
        // Hiérarchie des rôles
        if (roles.contains("SUPER_ADMIN")) {
            authorities.add("ROLE_SUPER_ADMIN");
            authorities.add("ROLE_ADMIN");
            authorities.add("ROLE_USER");

        } else if (roles.contains("ADMIN")) {
            authorities.add("ROLE_ADMIN");
            authorities.add("ROLE_USER");

        } else {
            authorities.add("ROLE_USER");
        }

        return authorities.stream()
            .map(SimpleGrantedAuthority::new)
            .toList();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return isVerified;
    }

    public String getVerificationToken() {
        return verificationToken;
    }

    public void setVerificationToken(String verificationToken) {
        this.verificationToken = verificationToken;
    }

    public LocalDateTime getResetTokenExpiration() {
        return resetTokenExpiration;
    }

    public void setResetTokenExpiration(LocalDateTime resetTokenExpiration) {
        this.resetTokenExpiration = resetTokenExpiration;
    }

    public LocalDateTime getVerificationTokenExpiration() {
        return verificationTokenExpiration;
    }

    public void setVerificationTokenExpiration(LocalDateTime verificationTokenExpiration) {
        this.verificationTokenExpiration = verificationTokenExpiration;
    }


    
}