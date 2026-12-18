package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.AssignTicketRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.response.AgentResponse;
import com.aniket.supportdesk.dto.response.DashboardResponse;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.service.AssignmentService;
import com.aniket.supportdesk.service.AuthService;
import com.aniket.supportdesk.service.DashboardService;
import com.aniket.supportdesk.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final TicketService ticketService;
    private final AssignmentService assignmentService;
    private final AuthService authService;
    private final DashboardService dashboardService;

    public AdminController(
            TicketService ticketService,
            AssignmentService assignmentService,
            AuthService authService,
            DashboardService dashboardService
    ) {
        this.ticketService = ticketService;
        this.assignmentService = assignmentService;
        this.authService = authService;
        this.dashboardService = dashboardService;
    }

    @GetMapping("/tickets")
    public ResponseEntity<List<TicketResponse>> getAllTickets() {
        List<TicketResponse> tickets = ticketService.getAccessibleTickets("ALL");
        return ResponseEntity.ok(tickets);
    }

    @PostMapping("/tickets/{id}/assign")
    public ResponseEntity<TicketDetailResponse> assignTicket(
            @PathVariable("id") Long ticketId,
            @Valid @RequestBody AssignTicketRequest request) {
        TicketDetailResponse response = assignmentService.assignTicket(ticketId, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/tickets/{id}/reassign")
    public ResponseEntity<TicketDetailResponse> reassignTicket(
            @PathVariable("id") Long ticketId,
            @Valid @RequestBody AssignTicketRequest request) {
        TicketDetailResponse response = assignmentService.reassignTicket(ticketId, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/agents")
    public ResponseEntity<List<AgentResponse>> getAllAgents() {
        List<AgentResponse> agents = authService.getAllAgents();
        return ResponseEntity.ok(agents);
    }

    @PostMapping("/agents")
    public ResponseEntity<AgentResponse> createAgent(@Valid @RequestBody RegisterRequest request) {
        AgentResponse created = authService.createAgent(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(dashboardService.getDashboardStats());
    }
}
