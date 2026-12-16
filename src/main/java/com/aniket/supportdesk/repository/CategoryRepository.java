package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository
        extends JpaRepository<Category, Long> {
    boolean existsByName(String name);
}