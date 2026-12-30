package com.library.auth.repository;

import com.library.auth.entity.Role;
import com.library.auth.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            SELECT u FROM User u
            WHERE u.role = :role
              AND (:active IS NULL OR u.active = :active)
              AND (:query IS NULL OR :query = '' OR
                   LOWER(u.name) LIKE LOWER(CONCAT('%', :query, '%')) OR
                   LOWER(u.email) LIKE LOWER(CONCAT('%', :query, '%')))
            """)
    Page<User> searchByRole(
            @Param("role") Role role,
            @Param("active") Boolean active,
            @Param("query") String query,
            Pageable pageable);
}
