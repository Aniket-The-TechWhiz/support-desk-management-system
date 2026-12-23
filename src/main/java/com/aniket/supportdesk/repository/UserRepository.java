package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<Users, Long> {
    boolean existsByEmail(String email);

    Optional<Users> findByEmail(String email);

    List<Users> findByRole(Roles role);

    List<Users> findByRoleAndActiveTrue(Roles role);

    Page<Users> findByRole(Roles role, Pageable pageable);

    long countByRole(Roles role);

    long countByRoleAndActiveTrue(Roles role);
}
