package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.entity.Category;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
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

    public TicketService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            TicketNumberGenerator ticketNumberGenerator
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.ticketNumberGenerator = ticketNumberGenerator;
    }

    @Transactional
    public TicketResponse createTicket(TicketCreateRequest request) {
        // 1. Validate & extract authenticated user
        Users currentUser = getAuthenticatedUser();

        // 2. Fetch category (ensure category is active if your entity supports isActive)
        Category category = categoryRepository.findById(request.getCategoryId().longValue())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category not found with id: " + request.getCategoryId()
                ));

        // 3. Build Ticket entity
        Ticket ticket = buildNewTicket(request, currentUser, category);

        // 4. Persist to database
        Ticket savedTicket = ticketRepository.save(ticket);

        // 5. Return mapped DTO
        return mapToResponse(savedTicket);
    }

    private Users getAuthenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new AccessDeniedException("User is not authenticated");
        }

        String email = authentication.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found: " + email));
    }

    private Ticket buildNewTicket(TicketCreateRequest request, Users currentUser, Category category) {
        LocalDateTime now = LocalDateTime.now();

        Ticket ticket = new Ticket();
        ticket.setTicket_number(ticketNumberGenerator.generateTicketNumber());
        ticket.setTitle(request.getTitle().trim());
        ticket.setDescription(request.getDescription().trim());
        ticket.setPriority(TicketPriority.valueOf(request.getPriority().trim().toUpperCase(Locale.ROOT)));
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
            response.setCreatedByName(formatFullName(ticket.getCreated_by()));
        }

        response.setCreatedAt(ticket.getCreated_at());
        response.setUpdatedAt(ticket.getUpdated_at());
        response.setVersion(ticket.getVersion());

        return response;
    }

    private String formatFullName(Users user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        return (first + " " + last).trim();
    }


    @Transactional(readOnly = true)
    public List<TicketResponse> getAccessibleTickets(String type) {
        Users currentUser = getAuthenticatedUser();
        String filter = (type != null) ? type.trim().toUpperCase(Locale.ROOT) : "ALL";
        List<Ticket> tickets;
        if("CREATED".equals(filter)){
            tickets=ticketRepository.findCreatedByUser(currentUser.getId());
        }else if("ASSIGNED".equals(filter) && currentUser.getRole()!= Roles.CUSTOMER){
            tickets = ticketRepository.findAssignedToUser(currentUser.getId());
        }else {
            tickets = switch (currentUser.getRole()) {
                case ADMIN -> ticketRepository.findAllOrderByCreatedAtDesc();
                case AGENT -> ticketRepository.findAgentAccessibleTickets(currentUser.getId());
                case CUSTOMER -> ticketRepository.findCreatedByUser(currentUser.getId());
            };
        }
        return tickets.stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketResponse getTicketDetails(Long tkt_id) {
        Users currentUser = getAuthenticatedUser();

        Ticket ticket = ticketRepository.findById(tkt_id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found with id: " + tkt_id));

        if (!hasAccess(currentUser, ticket)) {
            throw new AccessDeniedException("You do not have permission to view this ticket");
        }

        return mapToResponse(ticket);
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
}
