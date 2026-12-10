package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void registerUser(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email is already registered");
        }
        Users user = mapToUsers(request);
        userRepository.save(user);
    }

    private Users mapToUsers(RegisterRequest request) {
        Users user = new Users();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        String username = (request.getFirstName().trim() + "_" + request.getLastName().trim()).toLowerCase();
        user.setUserName(username);
        user.setActive(Boolean.TRUE);
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setRole(Roles.valueOf(request.getRole().trim().toUpperCase()));
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        return user;
    }
}
