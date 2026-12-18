package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.TicketHistoryResponse;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.TicketHistory;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.TicketHistoryRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class AuditService {

    private final TicketHistoryRepository ticketHistoryRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public AuditService(
            TicketHistoryRepository ticketHistoryRepository,
            TicketRepository ticketRepository,
            UserRepository userRepository
    ) {
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void logChange(Ticket ticket, Users changedBy, String fieldName, String oldValue, String newValue) {
        if (Objects.equals(oldValue, newValue)) {
            return;
        }

        TicketHistory history = new TicketHistory();
        history.setTicket(ticket);
        history.setChangedBy(changedBy);
        history.setFieldName(fieldName);
        history.setOldValue(oldValue);
        history.setNewValue(newValue);
        history.setChangedAt(LocalDateTime.now());

        ticketHistoryRepository.save(history);
    }

    @Transactional(readOnly = true)
    public List<TicketHistoryResponse> getTicketHistory(Long ticketId) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to view history for this ticket");
        }

        return ticketHistoryRepository.findByTicketIdOrderByChangedAtDesc(ticketId)
                .stream()
                .map(this::mapToResponse)
                .toList();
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

    private TicketHistoryResponse mapToResponse(TicketHistory history) {
        TicketHistoryResponse dto = new TicketHistoryResponse();
        dto.setId(history.getId());
        dto.setFieldName(history.getFieldName());
        dto.setOldValue(history.getOldValue());
        dto.setNewValue(history.getNewValue());
        dto.setChangedById(history.getChangedBy().getId());

        String first = history.getChangedBy().getFirstName() != null ? history.getChangedBy().getFirstName().trim() : "";
        String last = history.getChangedBy().getLastName() != null ? history.getChangedBy().getLastName().trim() : "";
        dto.setChangedByName((first + " " + last).trim());

        dto.setChangedAt(history.getChangedAt());
        return dto;
    }
}
