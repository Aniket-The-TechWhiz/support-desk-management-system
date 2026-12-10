package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Users;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<Users,Long> {
    boolean existsByEmail(String email);
}
