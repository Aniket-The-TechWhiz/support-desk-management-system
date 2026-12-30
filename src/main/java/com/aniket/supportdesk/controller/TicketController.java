package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.*;
import com.aniket.supportdesk.dto.response.PageResponse;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketHistoryResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.service.AssignmentService;
import com.aniket.supportdesk.service.AuditService;
import com.aniket.supportdesk.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final AuditService auditService;
    private final AssignmentService assignmentService;

    public TicketController(TicketService ticketService, AuditService auditService, AssignmentService assignmentService) {
        this.ticketService = ticketService;
        this.auditService = auditService;
        this.assignmentService = assignmentService;
    }

    @PostMapping
    public ResponseEntity<TicketResponse> createTicket(@Valid @RequestBody TicketCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ticketService.createTicket(request));
    }

    /** GET /api/tickets?page=0&size=10&status=OPEN&priority=HIGH&q=wifi&sortBy=createdAt&dir=desc */
    @GetMapping
    public ResponseEntity<PageResponse<TicketResponse>> getTickets(TicketSearchCriteria criteria) {
        return ResponseEntity.ok(ticketService.search(criteria));
    }

    @GetMapping("/my")
    public ResponseEntity<PageResponse<TicketResponse>> getMyTickets(TicketSearchCriteria criteria) {
        criteria.setType("CREATED");
        return ResponseEntity.ok(ticketService.search(criteria));
    }

    @GetMapping("/assigned")
    public ResponseEntity<PageResponse<TicketResponse>> getAssignedTickets(TicketSearchCriteria criteria) {
        criteria.setType("ASSIGNED");
        return ResponseEntity.ok(ticketService.search(criteria));
    }

    /** Unassigned OPEN tickets waiting for an agent (agents and admins). */
    @GetMapping("/unassigned")
    public ResponseEntity<PageResponse<TicketResponse>> getUnassignedTickets(TicketSearchCriteria criteria) {
        criteria.setType("UNASSIGNED");
        return ResponseEntity.ok(ticketService.search(criteria));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketDetailResponse> getTicketDetails(@PathVariable Long id) {
        return ResponseEntity.ok(ticketService.getTicketDetails(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TicketResponse> updateOwnTicket(
            @PathVariable Long id, @Valid @RequestBody TicketUpdateRequest request) {
        return ResponseEntity.ok(ticketService.updateOwnTicket(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TicketResponse> updateTicketStatus(
            @PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(ticketService.updateTicketStatus(id, request));
    }

    @PatchMapping("/{id}/priority")
    public ResponseEntity<TicketResponse> updateTicketPriority(
            @PathVariable Long id, @Valid @RequestBody PriorityUpdateRequest request) {
        return ResponseEntity.ok(ticketService.updateTicketPriority(id, request));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<TicketResponse> reopenTicket(@PathVariable Long id) {
        return ResponseEntity.ok(ticketService.reopenTicket(id));
    }

    /** Creator withdraws an unassigned OPEN ticket if they no longer need help. */
    @PostMapping("/{id}/withdraw")
    public ResponseEntity<TicketResponse> withdrawTicket(@PathVariable Long id) {
        return ResponseEntity.ok(ticketService.withdrawTicket(id));
    }

    /** Agent accepts an assigned ticket, or takes an unassigned one from the queue. */
    @PostMapping("/{id}/accept")
    public ResponseEntity<TicketDetailResponse> acceptTicket(@PathVariable Long id) {
        return ResponseEntity.ok(assignmentService.acceptTicket(id));
    }

    @PostMapping("/{id}/rating")
    public ResponseEntity<TicketResponse> rateTicket(
            @PathVariable Long id, @Valid @RequestBody RatingRequest request) {
        return ResponseEntity.ok(ticketService.rateTicket(id, request));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<TicketHistoryResponse>> getTicketHistory(@PathVariable Long id) {
        return ResponseEntity.ok(auditService.getTicketHistory(id));
    }
}
