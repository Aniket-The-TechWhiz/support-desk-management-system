package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.*;
import com.aniket.supportdesk.dto.response.PageResponse;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.entity.Category;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.NotificationType;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.CategoryRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.util.TicketSpecs;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

@Service
public class TicketService {

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "updatedAt", "updatedAt",
            "status", "status",
            "priority", "priority");

    private final TicketRepository ticketRepository;
    private final CategoryRepository categoryRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final TicketWorkflowService workflowService;
    private final CurrentUserService currentUserService;
    private final TicketAccess ticketAccess;
    private final TicketMapper mapper;

    public TicketService(
            TicketRepository ticketRepository,
            CategoryRepository categoryRepository,
            AuditService auditService,
            NotificationService notificationService,
            TicketWorkflowService workflowService,
            CurrentUserService currentUserService,
            TicketAccess ticketAccess,
            TicketMapper mapper
    ) {
        this.ticketRepository = ticketRepository;
        this.categoryRepository = categoryRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.workflowService = workflowService;
        this.currentUserService = currentUserService;
        this.ticketAccess = ticketAccess;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ create

    @Transactional
    public TicketResponse createTicket(TicketCreateRequest request) {
        Users me = currentUserService.getCurrentUser();
        Category category = getActiveCategory(request.getCategoryId().longValue());

        LocalDateTime now = LocalDateTime.now();

        Ticket ticket = new Ticket();
        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());
        ticket.setPriority(parsePriority(request.getPriority()));
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCreatedBy(me);
        ticket.setAssignedTo(null);
        ticket.setCategory(category);
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);

        Ticket saved = ticketRepository.save(ticket);

        // Public ticket number derived from the primary key: unique and concurrency-safe
        saved.setTicketNumber(String.format("SD-%d-%05d", now.getYear(), saved.getId()));

        auditService.logChange(saved, me, "ticket", null, "CREATED");

        notificationService.createNotification(me, saved, NotificationType.TICKET_CREATED,
                "Your ticket " + saved.getTicketNumber() + " was created");

        notificationService.notifyAdmins(saved, NotificationType.TICKET_CREATED,
                "New ticket " + saved.getTicketNumber() + " from " + mapper.fullName(me), me.getId());

        return mapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public PageResponse<TicketResponse> search(TicketSearchCriteria criteria) {
        Users me = currentUserService.getCurrentUser();

        String type = criteria.getType() == null
                ? "ALL"
                : criteria.getType().trim().toUpperCase(Locale.ROOT);

        Specification<Ticket> scope = switch (type) {
            case "CREATED" -> TicketSpecs.createdBy(me.getId());

            case "ASSIGNED" -> {
                if (me.getRole() == Roles.CUSTOMER) {
                    throw new AccessDeniedException("Customers do not have assigned tickets");
                }
                yield TicketSpecs.assignedTo(me.getId());
            }

            case "UNASSIGNED" -> {
                if (me.getRole() == Roles.CUSTOMER) {
                    throw new AccessDeniedException("Customers cannot view the unassigned queue");
                }
                yield TicketSpecs.unassignedQueue();
            }

            default -> TicketSpecs.visibleTo(me);
        };

        Specification<Ticket> spec = Specification.allOf(
                TicketSpecs.fetchAssociations(),
                scope,
                TicketSpecs.status(criteria.getStatus()),
                TicketSpecs.priority(criteria.getPriority()),
                TicketSpecs.category(criteria.getCategoryId()),
                TicketSpecs.text(criteria.getQ()));

        if (Boolean.TRUE.equals(criteria.getOverdue())) {
            spec = spec.and(TicketSpecs.overdue(LocalDateTime.now()));
        }

        String sortField = SORT_FIELDS.getOrDefault(criteria.getSortBy(), "createdAt");

        Sort.Direction direction = "asc".equalsIgnoreCase(criteria.getDir())
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        Pageable pageable = PageRequest.of(
                Math.max(criteria.getPage(), 0),
                Math.min(Math.max(criteria.getSize(), 1), 100),
                Sort.by(direction, sortField).and(Sort.by(Sort.Direction.DESC, "id")));

        return PageResponse.from(
                ticketRepository.findAll(spec, pageable).map(mapper::toResponse));
    }

    @Transactional(readOnly = true)
    public TicketDetailResponse getTicketDetails(Long ticketId) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        ticketAccess.requireAccess(
                me,
                ticket,
                "You do not have permission to view this ticket");

        return mapper.toDetail(ticket);
    }

    // ------------------------------------------------------------------ update

    @Transactional
    public TicketResponse updateOwnTicket(Long ticketId, TicketUpdateRequest request) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        if (!ticketAccess.isCreator(me, ticket)) {
            throw new AccessDeniedException("You can only update tickets that you created");
        }

        if (ticket.getStatus() == TicketStatus.RESOLVED
                || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Resolved or closed tickets cannot be updated");
        }

        TicketPriority newPriority = parsePriority(request.getPriority());

        if (me.getRole() == Roles.CUSTOMER && newPriority != ticket.getPriority()) {
            throw new AccessDeniedException(
                    "Priority can only be changed by the assigned agent or an admin");
        }

        Category newCategory = ticket.getCategory();

        if (!ticket.getCategory().getId().equals(request.getCategoryId().longValue())) {
            newCategory = getActiveCategory(request.getCategoryId().longValue());
        }

        String oldTitle = ticket.getTitle();
        String oldPriority = ticket.getPriority().name();
        String oldCategory = ticket.getCategory().getName();

        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());
        ticket.setPriority(newPriority);
        ticket.setCategory(newCategory);
        ticket.setUpdatedAt(LocalDateTime.now());

        auditService.logChange(ticket, me, "title", oldTitle, ticket.getTitle());
        auditService.logChange(ticket, me, "priority", oldPriority, newPriority.name());
        auditService.logChange(ticket, me, "category", oldCategory, newCategory.getName());

        return mapper.toResponse(ticketRepository.save(ticket));
    }

    @Transactional
    public TicketResponse updateTicketStatus(Long ticketId, StatusUpdateRequest request) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        TicketStatus newStatus = TicketStatus.valueOf(
                request.getStatus().trim().toUpperCase(Locale.ROOT));

        TicketStatus oldStatus = ticket.getStatus();

        switch (me.getRole()) {
            case CUSTOMER -> {
                if (!ticketAccess.isCreator(me, ticket) || newStatus != TicketStatus.CLOSED) {
                    throw new AccessDeniedException(
                            "Customers can only close their own resolved tickets");
                }
            }

            case AGENT -> {
                if (!ticketAccess.isAssignee(me, ticket)) {
                    throw new AccessDeniedException(
                            "You can only update tickets assigned to you");
                }
            }

            case ADMIN -> {
                // admins may update any ticket
            }
        }

        workflowService.validateManualChange(oldStatus, newStatus);

        LocalDateTime now = LocalDateTime.now();

        ticket.setStatus(newStatus);
        ticket.setUpdatedAt(now);

        if (newStatus == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(now);
        }

        if (newStatus == TicketStatus.CLOSED) {
            ticket.setClosedAt(now);

            if (ticket.getResolvedAt() == null) {
                ticket.setResolvedAt(now);
            }
        }

        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(saved, me, "status", oldStatus.name(), newStatus.name());

        NotificationType type = newStatus == TicketStatus.RESOLVED
                ? NotificationType.TICKET_RESOLVED
                : NotificationType.STATUS_CHANGED;

        String message = "Ticket " + saved.getTicketNumber()
                + " moved from " + oldStatus + " to " + newStatus;

        if (!ticketAccess.isCreator(me, saved)) {
            notificationService.createNotification(
                    saved.getCreatedBy(), saved, type, message);
        }

        if (saved.getAssignedTo() != null
                && !ticketAccess.isAssignee(me, saved)) {
            notificationService.createNotification(
                    saved.getAssignedTo(), saved, type, message);
        }

        return mapper.toResponse(saved);
    }

    @Transactional
    public TicketResponse updateTicketPriority(Long ticketId, PriorityUpdateRequest request) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        boolean allowed = me.getRole() == Roles.ADMIN
                || (me.getRole() == Roles.AGENT
                && ticketAccess.isAssignee(me, ticket));

        if (!allowed) {
            throw new AccessDeniedException(
                    "Only the assigned agent or an admin can change the priority");
        }

        if (ticket.getStatus() == TicketStatus.RESOLVED
                || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Priority cannot be changed on resolved or closed tickets");
        }

        TicketPriority newPriority = parsePriority(request.getPriority());
        TicketPriority oldPriority = ticket.getPriority();

        if (oldPriority == newPriority) {
            throw new InvalidTicketStateException(
                    "Ticket already has " + newPriority + " priority");
        }

        ticket.setPriority(newPriority);
        ticket.setUpdatedAt(LocalDateTime.now());

        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(
                saved, me, "priority", oldPriority.name(), newPriority.name());

        if (!ticketAccess.isCreator(me, saved)) {
            notificationService.createNotification(
                    saved.getCreatedBy(),
                    saved,
                    NotificationType.STATUS_CHANGED,
                    "Priority of " + saved.getTicketNumber() + " changed to " + newPriority);
        }

        return mapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ withdraw

    @Transactional
    public TicketResponse withdrawTicket(Long ticketId) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        if (!ticketAccess.isCreator(me, ticket)) {
            throw new AccessDeniedException(
                    "Only the ticket creator can withdraw this ticket");
        }

        if (ticket.getAssignedTo() != null) {
            throw new InvalidTicketStateException(
                    "Assigned tickets cannot be withdrawn. Contact the assigned agent or an admin");
        }

        TicketStatus oldStatus = ticket.getStatus();

        workflowService.validate(oldStatus, TicketStatus.WITHDRAWN);

        LocalDateTime now = LocalDateTime.now();

        ticket.setStatus(TicketStatus.WITHDRAWN);
        ticket.setWithdrawnAt(now);
        ticket.setUpdatedAt(now);

        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(
                saved,
                me,
                "status",
                oldStatus.name(),
                TicketStatus.WITHDRAWN.name());

        String message = "Ticket " + saved.getTicketNumber()
                + " was withdrawn by " + mapper.fullName(me);

        notificationService.notifyAdmins(
                saved,
                NotificationType.GENERAL,
                message,
                me.getId());

        return mapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ reopen

    @Transactional
    public TicketResponse reopenTicket(Long ticketId) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        if (!ticketAccess.isCreator(me, ticket) && me.getRole() != Roles.ADMIN) {
            throw new AccessDeniedException(
                    "Only the ticket creator or an admin can reopen this ticket");
        }

        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Closed tickets cannot be reopened. Please create a new ticket instead");
        }

        TicketStatus oldStatus = ticket.getStatus();

        workflowService.validate(oldStatus, TicketStatus.REOPENED);

        ticket.setStatus(TicketStatus.REOPENED);
        ticket.setResolvedAt(null);
        ticket.setClosedAt(null);
        ticket.setUpdatedAt(LocalDateTime.now());

        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(
                saved, me, "status", oldStatus.name(), TicketStatus.REOPENED.name());

        String message = "Ticket " + saved.getTicketNumber()
                + " was reopened by " + mapper.fullName(me);

        if (saved.getAssignedTo() != null
                && !ticketAccess.isAssignee(me, saved)) {
            notificationService.createNotification(
                    saved.getAssignedTo(),
                    saved,
                    NotificationType.TICKET_REOPENED,
                    message);
        }

        notificationService.notifyAdmins(
                saved,
                NotificationType.TICKET_REOPENED,
                message,
                me.getId());

        return mapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ rating

    @Transactional
    public TicketResponse rateTicket(Long ticketId, RatingRequest request) {
        Users me = currentUserService.getCurrentUser();
        Ticket ticket = loadTicket(ticketId);

        if (!ticketAccess.isCreator(me, ticket)) {
            throw new AccessDeniedException(
                    "Only the ticket creator can rate the support received");
        }

        if (ticket.getStatus() != TicketStatus.RESOLVED
                && ticket.getStatus() != TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Only resolved or closed tickets can be rated");
        }

        if (ticket.getRating() != null) {
            throw new InvalidTicketStateException(
                    "This ticket has already been rated");
        }

        ticket.setRating(request.getRating());

        String comment = request.getComment() == null
                ? null
                : request.getComment().trim();

        ticket.setRatingComment(
                comment == null || comment.isEmpty() ? null : comment);

        ticket.setUpdatedAt(LocalDateTime.now());

        Ticket saved = ticketRepository.save(ticket);

        auditService.logChange(
                saved, me, "rating", null, request.getRating() + "/5");

        notificationService.createNotification(
                saved.getAssignedTo(),
                saved,
                NotificationType.GENERAL,
                "Ticket " + saved.getTicketNumber()
                        + " was rated " + request.getRating() + "/5");

        return mapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ helpers

    private Ticket loadTicket(Long ticketId) {
        return ticketRepository.findByIdWithDetails(ticketId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ticket not found with id: " + ticketId));
    }

    private Category getActiveCategory(Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Category not found with id: " + categoryId));

        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new InvalidTicketStateException(
                    "Category is not active: " + category.getName());
        }

        return category;
    }

    private TicketPriority parsePriority(String value) {
        return TicketPriority.valueOf(
                value.trim().toUpperCase(Locale.ROOT));
    }
}