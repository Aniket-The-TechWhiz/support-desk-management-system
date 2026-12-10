package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.LoginRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.response.ProfileResponse;
import com.aniket.supportdesk.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest request){
        authService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("User Created");
    }

    @PostMapping("/login")
    public ResponseEntity<String> login(@Valid @RequestBody LoginRequest request){
        authService.loginUser(request);
        return ResponseEntity.ok("User Logged in");
    }
    @GetMapping("me")
    public ResponseEntity<ProfileResponse> getProfile(@RequestParam Long id){
        ProfileResponse response=authService.getProfile(id);
        return ResponseEntity.ok(response);
    }
}
