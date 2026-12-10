package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public ResponseEntity<String> register(@RequestBody RegisterRequest request){
        authService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED).body("User Created");
    }
}
