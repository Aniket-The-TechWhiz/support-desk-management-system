
package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.LoginRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.response.AuthResponse;
import com.aniket.supportdesk.dto.response.ProfileResponse;

import com.aniket.supportdesk.service.AuthService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // REGISTER
    @PostMapping("/register")
    public ResponseEntity<String> register(
            @Valid @RequestBody RegisterRequest request
    ) {

        authService.registerUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body("User registered successfully");
    }


    // LOGIN
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        AuthResponse response = authService.loginUser(request);

        return ResponseEntity.ok(response);
    }

    // LOGOUT USER
    @PostMapping("/logout")
    public ResponseEntity<String> logout() {

        return ResponseEntity.ok(
                "Logout successful. Please remove your access token."
        );
    }

    // GET LOGGED-IN USER PROFILE
    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> getProfile(
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        ProfileResponse response =
                authService.getProfileByEmail(
                        userDetails.getUsername()
                );

        return ResponseEntity.ok(response);
    }
}
