package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.LoginRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.response.ProfileResponse;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.exception.DuplicateResourceException;
import com.aniket.supportdesk.exception.InvalidCredentialsException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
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
        Users user = mapToUsers(request);
        if (emailExists(user)) {
            throw new DuplicateResourceException("User with email: "
                    +request.getEmail()+
                    " is already exists");
        }
        userRepository.save(user);
    }

    public void loginUser(LoginRequest request) {
        Users user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!user.getPassword().equals(request.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }
    }

    public ProfileResponse getProfile(Long id) {
        Users user=userRepository.
                findById(id).
                orElseThrow(()->new ResourceNotFoundException("Employee with id "+ id+" not found"));
        return mapToProfileResponse(user);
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

    private ProfileResponse mapToProfileResponse(Users user) {
        ProfileResponse response=new ProfileResponse();
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUserName(user.getUserName());
        response.setEmail(user.getEmail());
        String role=user.getRole().toString();
        response.setRole(role);
        return response;
    }
    private boolean emailExists(Users user){
        return userRepository.existsByEmail(user.getEmail());
    }
}
