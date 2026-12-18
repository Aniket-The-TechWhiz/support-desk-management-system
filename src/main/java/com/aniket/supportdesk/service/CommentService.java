package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.CommentRequest;
import com.aniket.supportdesk.dto.response.CommentResponse;
import com.aniket.supportdesk.entity.Comment;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.CommentRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public CommentService(
            CommentRepository commentRepository,
            TicketRepository ticketRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.commentRepository = commentRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public CommentResponse addComment(Long ticketId, CommentRequest request) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to comment on this ticket");
        }

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException("Cannot add comments to a CLOSED ticket. Reopen it first.");
        }

        boolean isInternal = Boolean.TRUE.equals(request.getInternalNote());
        if (isInternal && currentUser.getRole() == Roles.CUSTOMER) {
            throw new AccessDeniedException("Customers cannot create internal notes");
        }

        Comment comment = new Comment();
        comment.setTicket(ticket);
        comment.setUser(currentUser);
        comment.setMessage(request.getMessage().trim());
        comment.setInternalNote(isInternal);
        comment.setCreatedAt(LocalDateTime.now());

        Comment savedComment = commentRepository.save(comment);

        // Notify the other party (skip notifying customer for internal staff notes)
        sendCommentNotification(currentUser, ticket, isInternal);

        return mapToResponse(savedComment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long ticketId) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to view comments on this ticket");
        }

        List<Comment> comments = (currentUser.getRole() == Roles.CUSTOMER)
                ? commentRepository.findPublicCommentsByTicketId(ticketId)
                : commentRepository.findAllByTicketIdOrderByCreatedAtAsc(ticketId);

        return comments.stream()
                .map(this::mapToResponse)
                .toList();
    }

    private void sendCommentNotification(Users author, Ticket ticket, boolean isInternal) {
        String ticketNum = ticket.getTicket_number();
        String authorName = formatFullName(author);

        if (author.getRole() == Roles.CUSTOMER) {
            if (ticket.getAssigned_to() != null) {
                notificationService.createNotification(
                        ticket.getAssigned_to(),
                        ticket,
                        "New reply from " + authorName + " on ticket " + ticketNum
                );
            }
        } else if (!isInternal && ticket.getCreated_by() != null
                && !ticket.getCreated_by().getId().equals(author.getId())) {
            notificationService.createNotification(
                    ticket.getCreated_by(),
                    ticket,
                    authorName + " replied on your ticket " + ticketNum
            );
        }
    }

    private boolean hasAccess(Users user, Ticket ticket) {
        Long userId = user.getId();
        boolean isCreator = ticket.getCreated_by() != null && ticket.getCreated_by().getId().equals(userId);
        boolean isAssignee = ticket.getAssigned_to() != null && ticket.getAssigned_to().getId().equals(userId);

        return switch (user.getRole()) {
            case ADMIN -> true;
            case AGENT -> isCreator || isAssignee;
            case CUSTOMER -> isCreator;
        };
    }

    private Users getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new AccessDeniedException("User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    private CommentResponse mapToResponse(Comment comment) {
        CommentResponse dto = new CommentResponse();
        dto.setId(comment.getId());
        dto.setTicketId(comment.getTicket().getId());
        dto.setAuthorId(comment.getUser().getId());
        dto.setAuthorName(formatFullName(comment.getUser()));
        dto.setAuthorRole(comment.getUser().getRole().name());
        dto.setMessage(comment.getMessage());
        dto.setInternalNote(comment.getInternalNote());
        dto.setCreatedAt(comment.getCreatedAt());
        return dto;
    }

    private String formatFullName(Users user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        return (first + " " + last).trim();
    }
}
