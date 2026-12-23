package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.TicketHistoryResponse;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.TicketHistory;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.TicketHistoryRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class AuditService {

    private final TicketHistoryRepository ticketHistoryRepository;
    private final TicketRepository ticketRepository;
    private final CurrentUserService currentUserService;
    private final TicketAccess ticketAccess;
    private final TicketMapper mapper;

    public AuditService(
            TicketHistoryRepository ticketHistoryRepository,
            TicketRepository ticketRepository,
            CurrentUserService currentUserService,
            TicketAccess ticketAccess,
            TicketMapper mapper
    ) {
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.ticketRepository = ticketRepository;
        this.currentUserService = currentUserService;
        this.ticketAccess = ticketAccess;
        this.mapper = mapper;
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
        Users currentUser = currentUserService.getCurrentUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        ticketAccess.requireAccess(currentUser, ticket,
                "You do not have permission to view history for this ticket");

        return ticketHistoryRepository.findByTicketIdOrderByChangedAtDesc(ticketId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private TicketHistoryResponse mapToResponse(TicketHistory history) {
        TicketHistoryResponse dto = new TicketHistoryResponse();
        dto.setId(history.getId());
        dto.setFieldName(history.getFieldName());
        dto.setOldValue(history.getOldValue());
        dto.setNewValue(history.getNewValue());
        dto.setChangedById(history.getChangedBy().getId());
        dto.setChangedByName(mapper.fullName(history.getChangedBy()));
        dto.setChangedAt(history.getChangedAt());
        return dto;
    }
}
