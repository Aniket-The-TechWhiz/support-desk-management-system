package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.NotificationResponse;
import com.aniket.supportdesk.entity.Notification;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.NotificationType;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.NotificationRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            CurrentUserService currentUserService
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications() {
        Users currentUser = currentUserService.getCurrentUser();
        return notificationRepository.findAllByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return notificationRepository.countUnreadByUserId(userId);
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId) {
        Users currentUser = currentUserService.getCurrentUser();

        Notification notification = notificationRepository.findByIdWithTicket(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification not found with id: " + notificationId));

        if (!notification.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You do not have permission to update this notification");
        }

        if (!Boolean.TRUE.equals(notification.getRead())) {
            notification.setRead(true);
            notification = notificationRepository.save(notification);
        }
        return mapToResponse(notification);
    }

    @Transactional
    public void markAllAsRead() {
        Users currentUser = currentUserService.getCurrentUser();
        notificationRepository.markAllAsReadByUserId(currentUser.getId());
    }

    /** Internal API used by other services. A null recipient is ignored. */
    @Transactional
    public void createNotification(Users recipient, Ticket ticket, NotificationType type, String message) {
        if (recipient == null) {
            return;
        }
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setTicket(ticket);
        notification.setType(type);
        notification.setMessage(message.length() > 500 ? message.substring(0, 500) : message);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
    }

    /** Notify every active admin except the one who performed the action. */
    @Transactional
    public void notifyAdmins(Ticket ticket, NotificationType type, String message, Long excludeUserId) {
        for (Users admin : userRepository.findByRoleAndActiveTrue(Roles.ADMIN)) {
            if (!admin.getId().equals(excludeUserId)) {
                createNotification(admin, ticket, type, message);
            }
        }
    }

    private NotificationResponse mapToResponse(Notification n) {
        NotificationResponse dto = new NotificationResponse();
        dto.setId(n.getId());
        dto.setTicketId(n.getTicket().getId());
        dto.setTicketNumber(n.getTicket().getTicketNumber());
        dto.setType(n.getType().name());
        dto.setMessage(n.getMessage());
        dto.setRead(n.getRead());
        dto.setCreatedAt(n.getCreatedAt());
        return dto;
    }
}
