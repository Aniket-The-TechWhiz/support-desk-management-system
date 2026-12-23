package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.PageResponse;
import com.aniket.supportdesk.dto.response.UserSummaryResponse;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Admin-side user management (list users, activate / deactivate accounts). */
@Service
public class UserManagementService {

    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    public UserManagementService(UserRepository userRepository, CurrentUserService currentUserService) {
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummaryResponse> listUsers(Roles role, int page, int size) {
        requireAdmin();
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id"));
        Page<Users> users = role == null
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(role, pageable);
        return PageResponse.from(users.map(this::map));
    }

    @Transactional
    public UserSummaryResponse toggleActive(Long userId) {
        Users admin = requireAdmin();

        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (user.getId().equals(admin.getId())) {
            throw new InvalidTicketStateException("You cannot deactivate your own account");
        }

        user.setActive(!Boolean.TRUE.equals(user.getActive()));
        user.setUpdatedAt(LocalDateTime.now());
        return map(userRepository.save(user));
    }

    private Users requireAdmin() {
        Users user = currentUserService.getCurrentUser();
        if (user.getRole() != Roles.ADMIN) {
            throw new AccessDeniedException("Only admins can manage users");
        }
        return user;
    }

    private UserSummaryResponse map(Users u) {
        return new UserSummaryResponse(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(),
                u.getRole().name(), u.getActive(), u.getCreatedAt());
    }
}
