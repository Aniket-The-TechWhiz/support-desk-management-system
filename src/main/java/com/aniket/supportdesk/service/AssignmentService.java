package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.AssignTicketRequest;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.entity.AgentAssignment;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.NotificationType;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.AgentAssignmentRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import com.aniket.supportdesk.util.SlaPolicy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AssignmentService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AgentAssignmentRepository assignmentRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;
    private final TicketAccess ticketAccess;
    private final TicketMapper mapper;

    public AssignmentService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            AgentAssignmentRepository assignmentRepository,
            AuditService auditService,
            NotificationService notificationService,
            CurrentUserService currentUserService,
            TicketAccess ticketAccess,
            TicketMapper mapper
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.assignmentRepository = assignmentRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
        this.ticketAccess = ticketAccess;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ admin: assign

    @Transactional
    public TicketDetailResponse assignTicket(Long ticketId, AssignTicketRequest request) {
        Users admin = requireAdmin();
        Ticket ticket = getAssignableTicket(ticketId);

        if (ticket.getAssignedTo() != null) {
            throw new InvalidTicketStateException(
                    "Ticket is already assigned. Use reassign to change the agent");
        }

        Users agent = getValidAgent(request.getAgentId());
        applyFirstAssignment(ticket, agent, admin);
        return mapper.toDetail(ticket);
    }

    /** Least-active-tickets strategy: picks the active agent with the smallest current workload. */
    @Transactional
    public TicketDetailResponse autoAssignTicket(Long ticketId) {
        Users admin = requireAdmin();
        Ticket ticket = getAssignableTicket(ticketId);

        if (ticket.getAssignedTo() != null) {
            throw new InvalidTicketStateException(
                    "Ticket is already assigned. Use reassign to change the agent");
        }

        List<Users> agents = userRepository.findByRoleAndActiveTrue(Roles.AGENT);
        if (agents.isEmpty()) {
            throw new InvalidTicketStateException("No active agents are available");
        }

        Map<Long, Long> load = activeLoadByAgent();
        Users chosen = agents.stream()
                .min(Comparator.<Users>comparingLong(a -> load.getOrDefault(a.getId(), 0L))
                        .thenComparing(Users::getId))
                .orElseThrow();

        applyFirstAssignment(ticket, chosen, admin);
        return mapper.toDetail(ticket);
    }

    @Transactional
    public TicketDetailResponse reassignTicket(Long ticketId, AssignTicketRequest request) {
        Users admin = requireAdmin();
        Ticket ticket = getAssignableTicket(ticketId);

        Users previousAgent = ticket.getAssignedTo();
        if (previousAgent == null) {
            throw new InvalidTicketStateException("Ticket is not assigned yet. Use assign instead");
        }

        Users newAgent = getValidAgent(request.getAgentId());
        if (previousAgent.getId().equals(newAgent.getId())) {
            throw new InvalidTicketStateException("Ticket is already assigned to this agent");
        }

        LocalDateTime now = LocalDateTime.now();

        assignmentRepository.findActiveAssignmentByTicketId(ticket.getId())
                .ifPresent(active -> {
                    active.setUnassignedAt(now);
                    assignmentRepository.save(active);
                });
        assignmentRepository.save(newAssignment(ticket, newAgent, admin, now));

        ticket.setAssignedTo(newAgent);
        ticket.setUpdatedAt(now);
        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(saved, admin, "assigned_to",
                mapper.fullName(previousAgent), mapper.fullName(newAgent));

        notificationService.createNotification(newAgent, saved, NotificationType.TICKET_ASSIGNED,
                "Ticket " + saved.getTicketNumber() + " was assigned to you");
        notificationService.createNotification(previousAgent, saved, NotificationType.TICKET_ASSIGNED,
                "Ticket " + saved.getTicketNumber() + " was reassigned to " + mapper.fullName(newAgent));

        return mapper.toDetail(saved);
    }

    // ------------------------------------------------------------------ agent: accept

    /**
     * Agent accepts a ticket assigned to them (ASSIGNED -> IN_PROGRESS), or takes an
     * unassigned OPEN ticket from the queue (OPEN -> IN_PROGRESS).
     */
    @Transactional
    public TicketDetailResponse acceptTicket(Long ticketId) {
        Users me = currentUserService.getCurrentUser();
        if (me.getRole() != Roles.AGENT) {
            throw new AccessDeniedException("Only agents can accept tickets");
        }

        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        LocalDateTime now = LocalDateTime.now();
        TicketStatus oldStatus = ticket.getStatus();

        if (ticket.getAssignedTo() != null) {
            if (!ticketAccess.isAssignee(me, ticket)) {
                throw new AccessDeniedException("This ticket is assigned to another agent");
            }
            if (oldStatus != TicketStatus.ASSIGNED) {
                throw new InvalidTicketStateException("This ticket is not waiting to be accepted");
            }
        } else {
            if (oldStatus != TicketStatus.OPEN) {
                throw new InvalidTicketStateException("Only open tickets can be taken from the queue");
            }
            ticket.setAssignedTo(me);
            assignmentRepository.save(newAssignment(ticket, me, me, now));
            auditService.logChange(ticket, me, "assigned_to", null, mapper.fullName(me));
        }

        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket.setUpdatedAt(now);
        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(saved, me, "status", oldStatus.name(), TicketStatus.IN_PROGRESS.name());
        notificationService.createNotification(saved.getCreatedBy(), saved, NotificationType.STATUS_CHANGED,
                mapper.fullName(me) + " started working on " + saved.getTicketNumber());

        return mapper.toDetail(saved);
    }

    // ------------------------------------------------------------------ helpers

    public Map<Long, Long> activeLoadByAgent() {
        Map<Long, Long> load = new HashMap<>();
        for (Object[] row : ticketRepository.countByAgentAndStatuses(SlaPolicy.ACTIVE_STATUSES)) {
            load.put((Long) row[0], (Long) row[1]);
        }
        return load;
    }

    private void applyFirstAssignment(Ticket ticket, Users agent, Users actor) {
        LocalDateTime now = LocalDateTime.now();
        TicketStatus oldStatus = ticket.getStatus();

        ticket.setAssignedTo(agent);
        if (oldStatus == TicketStatus.OPEN) {
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        ticket.setUpdatedAt(now);
        Ticket saved = ticketRepository.save(ticket);

        assignmentRepository.save(newAssignment(saved, agent, actor, now));

        auditService.logChange(saved, actor, "assigned_to", null, mapper.fullName(agent));
        auditService.logChange(saved, actor, "status", oldStatus.name(), saved.getStatus().name());

        notificationService.createNotification(agent, saved, NotificationType.TICKET_ASSIGNED,
                "Ticket " + saved.getTicketNumber() + " was assigned to you");
        notificationService.createNotification(saved.getCreatedBy(), saved, NotificationType.TICKET_ASSIGNED,
                "Ticket " + saved.getTicketNumber() + " was assigned to " + mapper.fullName(agent));
    }

    private AgentAssignment newAssignment(Ticket ticket, Users agent, Users assignedBy, LocalDateTime at) {
        AgentAssignment assignment = new AgentAssignment();
        assignment.setTicket(ticket);
        assignment.setAgent(agent);
        assignment.setAssignedBy(assignedBy);
        assignment.setAssignedAt(at);
        assignment.setUnassignedAt(null);
        return assignment;
    }

    private Ticket getAssignableTicket(Long ticketId) {
        Ticket ticket = ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + ticketId));

        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException("Resolved or closed tickets cannot be assigned");
        }
        return ticket;
    }

    private Users getValidAgent(Long agentId) {
        Users agent = userRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Agent not found with id: " + agentId));

        if (agent.getRole() != Roles.AGENT) {
            throw new InvalidTicketStateException("Selected user is not an agent");
        }
        if (!Boolean.TRUE.equals(agent.getActive())) {
            throw new InvalidTicketStateException("Selected agent is not active");
        }
        return agent;
    }

    private Users requireAdmin() {
        Users user = currentUserService.getCurrentUser();
        if (user.getRole() != Roles.ADMIN) {
            throw new AccessDeniedException("Only admins can assign tickets");
        }
        return user;
    }
}
