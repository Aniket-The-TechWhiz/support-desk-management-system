package com.aniket.supportdesk.config;

import com.aniket.supportdesk.entity.Category;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.repository.CategoryRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CategoryRepository categoryRepository;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder,CategoryRepository categoryRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.categoryRepository=categoryRepository;
    }

    @Override
    public void run(String... args) {

        //user
        Users user1 = new Users(
                null,
                "Aniket",
                "Yelameli",
                "aniket_yelameli",
                "aniketyelameli@gmail.com",
                passwordEncoder.encode("aniket@1205"),
                Roles.CUSTOMER,
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        Users user2 = new Users(
                null,
                "Sandesh",
                "Yelameli",
                "sandesh_yelameli",
                "sandeshyelameli@gmail.com",
                passwordEncoder.encode("sandesh@1205"),
                Roles.CUSTOMER,
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        List<Users> usersToSave = List.of(user1, user2).stream()
                .filter(user -> !userRepository.existsByEmail(user.getEmail()))
                .toList();

        if (!usersToSave.isEmpty()) {
            userRepository.saveAll(usersToSave);
            System.out.println(usersToSave.size() + " default user(s) inserted successfully.");
        }

        //Category
        Category category1 = new Category(null, "Hardware", "Physical devices, computers, monitors, printers, and peripherals", true);
        Category category2 = new Category(null, "Software", "Operating systems, installed applications, bugs, and software licenses", true);
        Category category3 = new Category(null, "Network", "Wi-Fi, LAN connectivity, VPN access, firewalls, and server downtime", true);
        Category category4 = new Category(null, "Account Access", "Login failures, password resets, MFA issues, and role permissions", true);
        Category category5 = new Category(null, "Other", "General IT inquiries and requests not covered by other categories", true);

        List<Category> categoriesToSave = List.of(category1, category2, category3, category4, category5).stream()
                .filter(category -> !categoryRepository.existsByName(category.getName()))
                .toList();

        if (!categoriesToSave.isEmpty()) {
            categoryRepository.saveAll(categoriesToSave);
            System.out.println(categoriesToSave.size() + " default category(s) inserted successfully.");
        }

    }
}
