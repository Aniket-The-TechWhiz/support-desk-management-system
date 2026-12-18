
package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.PriorityUpdateRequest;
import com.aniket.supportdesk.dto.request.StatusUpdateRequest;
import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.request.TicketUpdateRequest;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.entity.Category;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.CategoryRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import com.aniket.supportdesk.util.TicketNumberGenerator;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final TicketNumberGenerator ticketNumberGenerator;
    private final AuditService auditService;

    public TicketService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            TicketNumberGenerator ticketNumberGenerator,
            AuditService auditService
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.ticketNumberGenerator = ticketNumberGenerator;
        this.auditService = auditService;
    }

    @Transactional
    public TicketResponse createTicket(TicketCreateRequest request) {
        Users currentUser = getAuthenticatedUser();

        Category category = categoryRepository.findById(
                request.getCategoryId().longValue()
        ).orElseThrow(() -> new ResourceNotFoundException(
                "Category not found with id: " + request.getCategoryId()
        ));

        Ticket ticket = buildNewTicket(request, currentUser, category);
        Ticket savedTicket = ticketRepository.save(ticket);

        return mapToResponse(savedTicket);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> getAccessibleTickets(String type) {
        Users currentUser = getAuthenticatedUser();

        String filter = (type != null)
                ? type.trim().toUpperCase(Locale.ROOT)
                : "ALL";

        List<Ticket> tickets;

        if ("CREATED".equals(filter)) {
            tickets = ticketRepository.findCreatedByUser(currentUser.getId());

        } else if ("ASSIGNED".equals(filter)) {

            if (currentUser.getRole() == Roles.CUSTOMER) {
                throw new AccessDeniedException(
                        "Customers do not have assigned tickets"
                );
            }

            tickets = ticketRepository.findAssignedToUser(currentUser.getId());

        } else {
            tickets = switch (currentUser.getRole()) {
                case ADMIN -> ticketRepository.findAllOrderByCreatedAtDesc();
                case AGENT -> ticketRepository.findAgentAccessibleTickets(
                        currentUser.getId()
                );
                case CUSTOMER -> ticketRepository.findCreatedByUser(
                        currentUser.getId()
                );
            };
        }

        return tickets.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketDetailResponse getTicketDetails(Long tktId) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(tktId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + tktId
                ));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException(
                    "You do not have permission to view this ticket"
            );
        }

        return mapToDetailResponse(ticket);
    }

    @Transactional
    public TicketResponse updateOwnTicket(
            Long tktId,
            TicketUpdateRequest request
    ) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(tktId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + tktId
                ));

        boolean isOwner = ticket.getCreated_by() != null
                && ticket.getCreated_by().getId().equals(currentUser.getId());

        if (!isOwner) {
            throw new AccessDeniedException(
                    "You can only update tickets that you created"
            );
        }

        if (ticket.getStatus() == TicketStatus.CLOSED
                || ticket.getStatus() == TicketStatus.RESOLVED) {
            throw new InvalidTicketStateException(
                    "Cannot update ticket in " + ticket.getStatus()
                            + " state. Reopen it first."
            );
        }

        Category category = categoryRepository.findById(
                request.getCategoryId().longValue()
        ).orElseThrow(() -> new ResourceNotFoundException(
                "Category not found with id: " + request.getCategoryId()
        ));

        // Capture old values before updating
        String oldTitle = ticket.getTitle();
        String oldPriority = ticket.getPriority().name();
        String oldCategory = ticket.getCategory_id().getName();

        TicketPriority newPriority = TicketPriority.valueOf(
                request.getPriority().trim().toUpperCase(Locale.ROOT)
        );

        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());
        ticket.setPriority(newPriority);
        ticket.setCategory_id(category);
        ticket.setUpdated_at(LocalDateTime.now());

        Ticket updatedTicket = ticketRepository.save(ticket);

        // Log changes after saving
        auditService.logChange(
                updatedTicket, currentUser,
                "title", oldTitle, updatedTicket.getTitle()
        );

        auditService.logChange(
                updatedTicket, currentUser,
                "priority", oldPriority, newPriority.name()
        );

        auditService.logChange(
                updatedTicket, currentUser,
                "category", oldCategory, category.getName()
        );

        return mapToResponse(updatedTicket);
    }

    @Transactional
    public TicketResponse updateTicketStatus(
            Long tktId,
            StatusUpdateRequest request
    ) {
        Users currentUser = getAuthenticatedUser();

        if (currentUser.getRole() == Roles.CUSTOMER) {
            throw new AccessDeniedException(
                    "Customers are not allowed to change ticket status"
            );
        }

        Ticket ticket = ticketRepository.findByIdWithDetails(tktId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + tktId
                ));

        if (currentUser.getRole() == Roles.AGENT) {
            boolean isAssignedAgent = ticket.getAssigned_to() != null
                    && ticket.getAssigned_to().getId()
                    .equals(currentUser.getId());

            if (!isAssignedAgent) {
                throw new AccessDeniedException(
                        "You can only update status for tickets assigned to you"
                );
            }
        }

        TicketStatus newStatus = TicketStatus.valueOf(
                request.getStatus().trim().toUpperCase(Locale.ROOT)
        );

        TicketStatus currentStatus = ticket.getStatus();

        validateStatusTransition(currentStatus, newStatus);

        LocalDateTime now = LocalDateTime.now();

        ticket.setStatus(newStatus);
        ticket.setUpdated_at(now);

        if (newStatus == TicketStatus.RESOLVED) {
            ticket.setResolved_at(now);

        } else if (newStatus == TicketStatus.CLOSED) {

            if (ticket.getResolved_at() == null) {
                ticket.setResolved_at(now);
            }

            ticket.setClosed_at(now);
        }

        Ticket savedTicket = ticketRepository.save(ticket);

        // Audit status transition
        auditService.logChange(
                savedTicket,
                currentUser,
                "status",
                currentStatus.name(),
                newStatus.name()
        );

        return mapToResponse(savedTicket);
    }

    @Transactional
    public TicketResponse updateTicketPriority(
            Long tktId,
            PriorityUpdateRequest request
    ) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(tktId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + tktId
                ));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException(
                    "You do not have permission to change this ticket's priority"
            );
        }

        if (ticket.getStatus() == TicketStatus.RESOLVED
                || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Cannot change priority for a ticket in "
                            + ticket.getStatus() + " state"
            );
        }

        TicketPriority newPriority = TicketPriority.valueOf(
                request.getPriority().trim().toUpperCase(Locale.ROOT)
        );

        if (ticket.getPriority() == newPriority) {
            throw new InvalidTicketStateException(
                    "Ticket priority is already " + newPriority
            );
        }

        // Capture old priority before updating
        String oldPriority = ticket.getPriority().name();

        ticket.setPriority(newPriority);
        ticket.setUpdated_at(LocalDateTime.now());

        Ticket savedTicket = ticketRepository.save(ticket);

        // Audit priority change
        auditService.logChange(
                savedTicket,
                currentUser,
                "priority",
                oldPriority,
                newPriority.name()
        );

        return mapToResponse(savedTicket);
    }

    @Transactional
    public TicketResponse reopenTicket(Long tktId) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findByIdWithDetails(tktId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ticket not found with id: " + tktId
                ));

        boolean isCreator = ticket.getCreated_by() != null
                && ticket.getCreated_by().getId().equals(currentUser.getId());

        boolean isAdmin = currentUser.getRole() == Roles.ADMIN;

        if (!isCreator && !isAdmin) {
            throw new AccessDeniedException(
                    "Only the ticket creator or an admin can reopen this ticket"
            );
        }

        if (ticket.getStatus() != TicketStatus.RESOLVED
                && ticket.getStatus() != TicketStatus.CLOSED) {
            throw new InvalidTicketStateException(
                    "Only RESOLVED or CLOSED tickets can be reopened. "
                            + "Current status: " + ticket.getStatus()
            );
        }

        // Capture old status before reopening
        String oldStatus = ticket.getStatus().name();

        ticket.setStatus(TicketStatus.OPEN);
        ticket.setResolved_at(null);
        ticket.setClosed_at(null);
        ticket.setUpdated_at(LocalDateTime.now());

        Ticket savedTicket = ticketRepository.save(ticket);

        // Audit reopening
        auditService.logChange(
                savedTicket,
                currentUser,
                "status",
                oldStatus,
                TicketStatus.OPEN.name()
        );

        return mapToResponse(savedTicket);
    }

    private Users getAuthenticatedUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Authenticated user not found: " + email
                ));
    }

    private Ticket buildNewTicket(
            TicketCreateRequest request,
            Users currentUser,
            Category category
    ) {
        LocalDateTime now = LocalDateTime.now();

        Ticket ticket = new Ticket();

        ticket.setTicket_number(
                ticketNumberGenerator.generateTicketNumber()
        );

        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());

        ticket.setPriority(
                TicketPriority.valueOf(
                        request.getPriority().trim().toUpperCase(Locale.ROOT)
                )
        );

        ticket.setStatus(TicketStatus.OPEN);

        ticket.setCreated_by(currentUser);
        ticket.setCategory_id(category);
        ticket.setAssigned_to(null);

        ticket.setCreated_at(now);
        ticket.setUpdated_at(now);

        return ticket;
    }

    private TicketResponse mapToResponse(Ticket ticket) {
        TicketResponse response = new TicketResponse();

        response.setId(ticket.getId());
        response.setTicketNumber(ticket.getTicket_number());
        response.setTitle(ticket.getTitle());
        response.setDescription(ticket.getDescription());
        response.setPriority(ticket.getPriority().name());
        response.setStatus(ticket.getStatus().name());

        if (ticket.getCategory_id() != null) {
            response.setCategoryId(ticket.getCategory_id().getId());
            response.setCategoryName(ticket.getCategory_id().getName());
        }

        if (ticket.getCreated_by() != null) {
            response.setCreatedById(ticket.getCreated_by().getId());
            response.setCreatedByName(
                    formatFullName(ticket.getCreated_by())
            );
        }

        response.setCreatedAt(ticket.getCreated_at());
        response.setUpdatedAt(ticket.getUpdated_at());
        response.setVersion(ticket.getVersion());

        return response;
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

    private boolean hasAccess(Users user, Ticket ticket) {
        Long userId = user.getId();

        boolean isCreator = ticket.getCreated_by() != null
                && ticket.getCreated_by().getId().equals(userId);

        boolean isAssignee = ticket.getAssigned_to() != null
                && ticket.getAssigned_to().getId().equals(userId);

        return switch (user.getRole()) {
            case ADMIN -> true;
            case AGENT -> isCreator || isAssignee;
            case CUSTOMER -> isCreator;
        };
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

    private void validateStatusTransition(
            TicketStatus current,
            TicketStatus next
    ) {
        if (current == next) {
            throw new InvalidTicketStateException(
                    "Ticket is already in " + current + " status"
            );
        }

        boolean isValid = switch (current) {

            case OPEN -> next == TicketStatus.IN_PROGRESS
                    || next == TicketStatus.PENDING
                    || next == TicketStatus.RESOLVED
                    || next == TicketStatus.CLOSED;

            case IN_PROGRESS -> next == TicketStatus.PENDING
                    || next == TicketStatus.RESOLVED
                    || next == TicketStatus.CLOSED;

            case PENDING -> next == TicketStatus.IN_PROGRESS
                    || next == TicketStatus.RESOLVED
                    || next == TicketStatus.CLOSED;

            case RESOLVED -> next == TicketStatus.CLOSED
                    || next == TicketStatus.IN_PROGRESS;

            case CLOSED -> false;
        };

        if (!isValid) {
            throw new InvalidTicketStateException(
                    "Cannot transition ticket from "
                            + current + " to " + next
            );
        }
    }
}
