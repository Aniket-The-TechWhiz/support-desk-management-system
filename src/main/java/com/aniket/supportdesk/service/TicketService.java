
package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.entity.Category;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.repository.CategoryRepository;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.Locale;
import java.util.UUID;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;

    public TicketService(
            TicketRepository ticketRepository,
            UserRepository userRepository,
            CategoryRepository categoryRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    // CREATE TICKET
    @Transactional
    public TicketResponse createTicket(TicketCreateRequest request) {

        // 1. Get logged-in user's email from JWT
        String email = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        // 2. Fetch current user
        Users currentUser = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found")
                );

        // 3. Fetch category
        Category category = categoryRepository.findById(
                request.getCategoryId().longValue()
        ).orElseThrow(() ->
                new ResourceNotFoundException("Category not found")
        );

        // 4. Map request to Ticket entity
        Ticket ticket = mapToTicket(request, currentUser, category);

        // 5. Save ticket
        Ticket savedTicket = ticketRepository.save(ticket);

        // 6. Map saved entity to response
        return mapToResponse(savedTicket);
    }


    // MAP REQUEST DTO TO TICKET ENTITY
    private Ticket mapToTicket(
            TicketCreateRequest request,
            Users currentUser,
            Category category
    ) {

        Ticket ticket = new Ticket();

        ticket.setTitle(request.getTitle().trim());

        ticket.setDescription(request.getDescription().trim());

        ticket.setPriority(
                TicketPriority.valueOf(
                        request.getPriority().toUpperCase(Locale.ROOT)
                )
        );

        // Default status for new ticket
        ticket.setStatus(TicketStatus.OPEN);

        // Set relationships
        ticket.setCreated_by(currentUser);

        ticket.setCategory_id(category);

        // No agent assigned initially
        ticket.setAssigned_to(null);

        // Generate unique ticket number
        String ticketNumber = "TKT-" + Year.now().getValue()
                + "-" + UUID.randomUUID()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);

        ticket.setTicket_number(ticketNumber);

        // Set timestamps
        LocalDateTime now = LocalDateTime.now();

        ticket.setCreated_at(now);
        ticket.setUpdated_at(now);

        return ticket;
    }


    // MAP TICKET ENTITY TO RESPONSE DTO
    private TicketResponse mapToResponse(Ticket ticket) {

        TicketResponse response = new TicketResponse();

        response.setId(ticket.getId());

        response.setTicketNumber(ticket.getTicket_number());

        response.setTitle(ticket.getTitle());

        response.setDescription(ticket.getDescription());

        response.setPriority(ticket.getPriority().name());

        response.setStatus(ticket.getStatus().name());

        response.setCategoryId(ticket.getCategory_id().getId());

        response.setCategoryName(ticket.getCategory_id().getName());

        response.setCreatedById(ticket.getCreated_by().getId());

        response.setCreatedByName(
                ticket.getCreated_by().getFirstName()
                        + " "
                        + ticket.getCreated_by().getLastName()
        );

        response.setCreatedAt(ticket.getCreated_at());

        response.setUpdatedAt(ticket.getUpdated_at());

        response.setVersion(ticket.getVersion());

        return response;
    }
}
