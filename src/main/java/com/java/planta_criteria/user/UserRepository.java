package com.java.planta_criteria.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface UserRepository extends JpaRepository<Users, Integer> {
    Optional<Users> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    Optional<Users> findByResetToken(String resetToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Users u
        WHERE u.email = :email
        """)
    Optional<Users> findByEmailForUpdate(
        @Param("email") String email
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Users u
        WHERE u.resetToken = :resetToken
        """)
    Optional<Users> findByResetTokenForUpdate(
        @Param("resetToken") String resetToken
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Users u
        WHERE u.id = :id
        """)
    Optional<Users> findByIdForUpdate(
        @Param("id") Integer id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Users u
        WHERE u.verificationToken = :token
        """)
    Optional<Users> findByVerificationTokenForUpdate(
        @Param("token") String token
    );
}
