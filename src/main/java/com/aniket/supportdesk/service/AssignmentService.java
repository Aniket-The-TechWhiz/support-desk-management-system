
package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.AssignTicketRequest;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.entity.AgentAssignment;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.AgentAssignmentRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AssignmentService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AgentAssignmentRepository agentAssignmentRepository;
    private final AuditService auditService;

    public AssignmentService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            AgentAssignmentRepository agentAssignmentRepository,
            AuditService auditService
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.agentAssignmentRepository = agentAssignmentRepository;
        this.auditService = auditService;
    }

    @Transactional
    public TicketDetailResponse assignTicket(
            Long ticketId,
            AssignTicketRequest request
    ) {
        Users admin = getAuthenticatedAdmin();
        Ticket ticket = getAssignableTicket(ticketId);

        if (ticket.getAssigned_to() != null) {
            throw new InvalidTicketStateException(
                    "Ticket is already assigned. Use PATCH /api/admin/tickets/"
                            + ticketId + "/reassign instead."
            );
        }

        Users agent = getValidAgent(request.getAgentId());
        LocalDateTime now = LocalDateTime.now();

        // Capture old status before updating
        TicketStatus oldStatus = ticket.getStatus();

        ticket.setAssigned_to(agent);

        if (ticket.getStatus() == TicketStatus.OPEN) {
            ticket.setStatus(TicketStatus.IN_PROGRESS);
        }

        ticket.setUpdated_at(now);

        Ticket savedTicket = ticketRepository.save(ticket);

        // Create assignment history record
        AgentAssignment assignment = new AgentAssignment();
        assignment.setTicket(savedTicket);
        assignment.setAgent(agent);
        assignment.setAssignedBy(admin);
        assignment.setAssignedAt(now);

        agentAssignmentRepository.save(assignment);

        // Audit agent assignment
        auditService.logChange(
                savedTicket,
                admin,
                "assigned_to",
                "UNASSIGNED",
                formatFullName(agent)
        );

        // Audit automatic status transition
        auditService.logChange(
                savedTicket,
                admin,
                "status",
                oldStatus.name(),
                savedTicket.getStatus().name()
        );

        return mapToDetailResponse(savedTicket);
    }

    @Transactional
    public TicketDetailResponse reassignTicket(
            Long ticketId,
            AssignTicketRequest request
    ) {
        Users admin = getAuthenticatedAdmin();
        Ticket ticket = getAssignableTicket(ticketId);

        if (ticket.getAssigned_to() == null) {
            throw new InvalidTicketStateException(
                    "Ticket is not assigned yet. Use POST /api/admin/tickets/"
                            + ticketId + "/assign first."
            );
        }

        if (ticket.getAssigned_to().getId().equals(request.getAgentId())) {
            throw new InvalidTicketStateException(
                    "Ticket is already assigned to this agent"
            );
        }

        Users newAgent = getValidAgent(request.getAgentId());
        LocalDateTime now = LocalDateTime.now();

        // Capture previous agent name before updating
        String previousAgentName = formatFullName(ticket.getAssigned_to());

        // Close previous active assignment history row
        agentAssignmentRepository.findActiveAssignmentByTicketId(ticketId)
                .ifPresent(active -> {
                    active.setUnassignedAt(now);
                    agentAssignmentRepository.save(active);
                });

        // Update ticket to new agent
        ticket.setAssigned_to(newAgent);
        ticket.setUpdated_at(now);

        Ticket savedTicket = ticketRepository.save(ticket);

        // Create new active assignment history row
        AgentAssignment newAssignment = new AgentAssignment();
        newAssignment.setTicket(savedTicket);
        newAssignment.setAgent(newAgent);
        newAssignment.setAssignedBy(admin);
        newAssignment.setAssignedAt(now);

        agentAssignmentRepository.save(newAssignment);

        // Audit reassignment
        auditService.logChange(
                savedTicket,
                admin,
                "assigned_to",
                previousAgentName,
                formatFullName(newAgent)
        );

        return mapToDetailResponse(savedTicket);
    }

    private Ticket getAssignableTicket(Long ticketId) {
        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + ticketId
                ));

        if (ticket.getStatus() == TicketStatus.RESOLVED
                || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Cannot assign or reassign a ticket in "
                            + ticket.getStatus() + " state"
            );
        }

        return ticket;
    }

    private Users getValidAgent(Long agentId) {
        Users user = userRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Agent not found with id: " + agentId
                ));

        if (user.getRole() != Roles.AGENT) {
            throw new InvalidTicketStateException(
                    "User with id " + agentId + " is not an AGENT"
            );
        }

        return user;
    }

    private Users getAuthenticatedAdmin() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new AccessDeniedException("User is not authenticated");
        }

        Users currentUser = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Authenticated user not found"
                ));

        if (currentUser.getRole() != Roles.ADMIN) {
            throw new AccessDeniedException(
                    "Only admins can assign or reassign tickets"
            );
        }

        return currentUser;
    }

    private TicketDetailResponse mapToDetailResponse(Ticket ticket) {
        TicketDetailResponse dto = new TicketDetailResponse();

        dto.setId(ticket.getId());
        dto.setTicketNumber(ticket.getTicket_number());
        dto.setTitle(ticket.getTitle());
        dto.setDescription(ticket.getDescription());
        dto.setPriority(ticket.getPriority().name());
        dto.setStatus(ticket.getStatus().name());

        dto.setCategoryId(ticket.getCategory_id().getId());
        dto.setCategoryName(ticket.getCategory_id().getName());

        dto.setCreatedById(ticket.getCreated_by().getId());
        dto.setCreatedByName(
                formatFullName(ticket.getCreated_by())
        );

        if (ticket.getAssigned_to() != null) {
            dto.setAssignedToId(ticket.getAssigned_to().getId());
            dto.setAssignedToName(
                    formatFullName(ticket.getAssigned_to())
            );
        }

        dto.setCreatedAt(ticket.getCreated_at());
        dto.setUpdatedAt(ticket.getUpdated_at());
        dto.setResolvedAt(ticket.getResolved_at());
        dto.setClosedAt(ticket.getClosed_at());
        dto.setVersion(ticket.getVersion());

        return dto;
    }

    private String formatFullName(Users user) {
        String first = user.getFirstName() != null
                ? user.getFirstName().trim()
                : "";

        String last = user.getLastName() != null
                ? user.getLastName().trim()
                : "";

        return (first + " " + last).trim();
    }
}
