
package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.LoginRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.response.AgentResponse;
import com.aniket.supportdesk.dto.response.AuthResponse;
import com.aniket.supportdesk.dto.response.ProfileResponse;

import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;

import com.aniket.supportdesk.exception.DuplicateResourceException;
import com.aniket.supportdesk.exception.InvalidCredentialsException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;

import com.aniket.supportdesk.repository.UserRepository;

import com.aniket.supportdesk.security.JwtService;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    // REGISTER USER
    @Transactional
    public void registerUser(RegisterRequest request) {

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException(
                    "User with this email already exists"
            );
        }

        Users user = mapToUsers(request);

        user.setEmail(email);

        // Never store plain text passwords
        user.setPassword(
                passwordEncoder.encode(request.getPassword())
        );

        // Public registration always creates CUSTOMER
        user.setRole(Roles.CUSTOMER);

        user.setActive(Boolean.TRUE);

        LocalDateTime now = LocalDateTime.now();

        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        userRepository.save(user);
    }


    // LOGIN USER
    public AuthResponse loginUser(LoginRequest request) {

        String email = request.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        Authentication authentication;

        try {

            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            email,
                            request.getPassword()
                    )
            );

        } catch (AuthenticationException exception) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        UserDetails userDetails =
                (UserDetails) authentication.getPrincipal();

        String token = jwtService.generateToken(userDetails);

        Users user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        ProfileResponse profile = mapToProfileResponse(user);

        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs() / 1000,
                profile
        );
    }


    // GET CURRENT USER PROFILE
    @Transactional(readOnly = true)
    public ProfileResponse getProfileByEmail(String email) {

        Users user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        return mapToProfileResponse(user);
    }

    @Transactional
    public AgentResponse createAgent(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("User with this email already exists");
        }

        Users agent = mapToUsers(request);
        agent.setEmail(email);
        agent.setPassword(passwordEncoder.encode(request.getPassword()));
        agent.setRole(Roles.AGENT);
        agent.setActive(Boolean.TRUE);

        LocalDateTime now = LocalDateTime.now();
        agent.setCreatedAt(now);
        agent.setUpdatedAt(now);

        Users savedAgent = userRepository.save(agent);
        return mapToAgentResponse(savedAgent);
    }

    // LIST ALL AGENTS (Admin only)
    @Transactional(readOnly = true)
    public List<AgentResponse> getAllAgents() {
        return userRepository.findByRole(Roles.AGENT)
                .stream()
                .map(this::mapToAgentResponse)
                .toList();
    }

    private AgentResponse mapToAgentResponse(Users user) {
        AgentResponse response = new AgentResponse();
        response.setId(user.getId());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUserName(user.getUserName());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole().name());
        response.setActive(user.getActive());
        response.setCreatedAt(user.getCreatedAt());
        return response;
    }

    // MAP REQUEST TO ENTITY
    private Users mapToUsers(RegisterRequest request) {

        Users user = new Users();

        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());

        String username = (
                request.getFirstName().trim()
                        + "_"
                        + request.getLastName().trim()
        ).toLowerCase(Locale.ROOT);

        user.setUserName(username);

        return user;
    }


    // MAP ENTITY TO PROFILE RESPONSE
    private ProfileResponse mapToProfileResponse(Users user) {

        ProfileResponse response = new ProfileResponse();

        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUserName(user.getUserName());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole().name());

        return response;
    }
}
