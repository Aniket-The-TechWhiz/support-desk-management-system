package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.CommentRequest;
import com.aniket.supportdesk.dto.response.CommentResponse;
import com.aniket.supportdesk.entity.Comment;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.NotificationType;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.CommentRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;
    private final TicketAccess ticketAccess;
    private final TicketMapper mapper;

    public CommentService(
            CommentRepository commentRepository,
            TicketRepository ticketRepository,
            NotificationService notificationService,
            CurrentUserService currentUserService,
            TicketAccess ticketAccess,
            TicketMapper mapper
    ) {
        this.commentRepository = commentRepository;
        this.ticketRepository = ticketRepository;
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
        this.ticketAccess = ticketAccess;
        this.mapper = mapper;
    }

    @Transactional
    public CommentResponse addComment(Long ticketId, CommentRequest request) {
        Users me = currentUserService.getCurrentUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        ticketAccess.requireAccess(me, ticket, "You do not have permission to comment on this ticket");

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException("Cannot add comments to a closed ticket");
        }

        boolean internal = Boolean.TRUE.equals(request.getInternalNote());
        if (internal && me.getRole() == Roles.CUSTOMER) {
            throw new AccessDeniedException("Customers cannot create internal notes");
        }

        Comment comment = new Comment();
        comment.setTicket(ticket);
        comment.setUser(me);
        comment.setMessage(request.getMessage().trim());
        comment.setInternalNote(internal);
        comment.setCreatedAt(LocalDateTime.now());

        Comment saved = commentRepository.save(comment);
        sendCommentNotifications(me, ticket, internal);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long ticketId) {
        Users me = currentUserService.getCurrentUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        ticketAccess.requireAccess(me, ticket, "You do not have permission to view comments for this ticket");

        List<Comment> comments = me.getRole() == Roles.CUSTOMER
                ? commentRepository.findPublicCommentsByTicketId(ticketId)
                : commentRepository.findAllByTicketIdOrderByCreatedAtAsc(ticketId);

        return comments.stream().map(this::mapToResponse).toList();
    }

    private void sendCommentNotifications(Users author, Ticket ticket, boolean internal) {
        String text = mapper.fullName(author) + " commented on " + ticket.getTicketNumber();

        if (internal) {
            // internal notes are for staff only
            if (ticket.getAssignedTo() != null && !ticketAccess.isAssignee(author, ticket)) {
                notificationService.createNotification(ticket.getAssignedTo(), ticket,
                        NotificationType.NEW_COMMENT, mapper.fullName(author)
                                + " added an internal note on " + ticket.getTicketNumber());
            }
            return;
        }

        if (author.getRole() == Roles.CUSTOMER) {
            if (ticket.getAssignedTo() != null) {
                notificationService.createNotification(ticket.getAssignedTo(), ticket,
                        NotificationType.NEW_COMMENT, text);
            } else {
                notificationService.notifyAdmins(ticket, NotificationType.NEW_COMMENT, text, author.getId());
            }
        } else if (!ticketAccess.isCreator(author, ticket)) {
            notificationService.createNotification(ticket.getCreatedBy(), ticket,
                    NotificationType.NEW_COMMENT, text);
        }
    }

    private CommentResponse mapToResponse(Comment comment) {
        CommentResponse dto = new CommentResponse();
        dto.setId(comment.getId());
        dto.setTicketId(comment.getTicket().getId());
        dto.setAuthorId(comment.getUser().getId());
        dto.setAuthorName(mapper.fullName(comment.getUser()));
        dto.setAuthorRole(comment.getUser().getRole().name());
        dto.setMessage(comment.getMessage());
        dto.setInternalNote(comment.getInternalNote());
        dto.setCreatedAt(comment.getCreatedAt());
        return dto;
    }
}
