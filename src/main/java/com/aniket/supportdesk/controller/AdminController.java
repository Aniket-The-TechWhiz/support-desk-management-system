package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.AssignTicketRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.dto.response.*;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.service.*;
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
    private final UserManagementService userManagementService;

    public AdminController(
            TicketService ticketService,
            AssignmentService assignmentService,
            AuthService authService,
            DashboardService dashboardService,
            UserManagementService userManagementService
    ) {
        this.ticketService = ticketService;
        this.assignmentService = assignmentService;
        this.authService = authService;
        this.dashboardService = dashboardService;
        this.userManagementService = userManagementService;
    }

    /** All tickets. Supports ?type=UNASSIGNED, ?overdue=true and the usual filters / paging. */
    @GetMapping("/tickets")
    public ResponseEntity<PageResponse<TicketResponse>> getAllTickets(TicketSearchCriteria criteria) {
        return ResponseEntity.ok(ticketService.search(criteria));
    }

    @PostMapping("/tickets/{id}/assign")
    public ResponseEntity<TicketDetailResponse> assignTicket(
            @PathVariable Long id, @Valid @RequestBody AssignTicketRequest request) {
        return ResponseEntity.ok(assignmentService.assignTicket(id, request));
    }

    /** Least-active-tickets automatic assignment. */
    @PostMapping("/tickets/{id}/auto-assign")
    public ResponseEntity<TicketDetailResponse> autoAssignTicket(@PathVariable Long id) {
        return ResponseEntity.ok(assignmentService.autoAssignTicket(id));
    }

    @PatchMapping("/tickets/{id}/reassign")
    public ResponseEntity<TicketDetailResponse> reassignTicket(
            @PathVariable Long id, @Valid @RequestBody AssignTicketRequest request) {
        return ResponseEntity.ok(assignmentService.reassignTicket(id, request));
    }

    @GetMapping("/agents")
    public ResponseEntity<List<AgentResponse>> getAllAgents() {
        return ResponseEntity.ok(authService.getAllAgents());
    }

    @GetMapping("/agents/workload")
    public ResponseEntity<List<AgentWorkloadResponse>> getAgentWorkload() {
        return ResponseEntity.ok(dashboardService.getAgentWorkload());
    }

    @PostMapping("/agents")
    public ResponseEntity<AgentResponse> createAgent(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.createAgent(request));
    }

    @GetMapping("/users")
    public ResponseEntity<PageResponse<UserSummaryResponse>> getUsers(
            @RequestParam(required = false) Roles role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(userManagementService.listUsers(role, page, size));
    }

    @PatchMapping("/users/{id}/toggle-active")
    public ResponseEntity<UserSummaryResponse> toggleUserActive(@PathVariable Long id) {
        return ResponseEntity.ok(userManagementService.toggleActive(id));
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(dashboardService.getDashboardStats());
    }
}
