package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.PriorityUpdateRequest;
import com.aniket.supportdesk.dto.request.StatusUpdateRequest;
import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.request.TicketUpdateRequest;
import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketHistoryResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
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

    public TicketController(TicketService ticketService,AuditService auditService) {
        this.ticketService = ticketService;
        this.auditService=auditService;
    }

    @PostMapping
    public ResponseEntity<TicketResponse> createTicket(@Valid @RequestBody TicketCreateRequest request) {
        TicketResponse response = ticketService.createTicket(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<TicketResponse>> getTickets(
            @RequestParam(required = false, defaultValue = "ALL") String type) {
        List<TicketResponse> tickets = ticketService.getAccessibleTickets(type);
        return ResponseEntity.ok(tickets);
    }

    @GetMapping("/my")
    public ResponseEntity<List<TicketResponse>> getMyTickets() {
        List<TicketResponse> tickets = ticketService.getAccessibleTickets("CREATED");
        return ResponseEntity.ok(tickets);
    }

    @GetMapping("/assigned")
    public ResponseEntity<List<TicketResponse>> getAssignedTickets() {
        List<TicketResponse> tickets = ticketService.getAccessibleTickets("ASSIGNED");
        return ResponseEntity.ok(tickets);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketDetailResponse> getTicketDetails(@PathVariable("id") Long tktId) {
        TicketDetailResponse response = ticketService.getTicketDetails(tktId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TicketResponse> updateOwnTicket(
            @PathVariable("id") Long tktId,
            @Valid @RequestBody TicketUpdateRequest request) {
        TicketResponse response = ticketService.updateOwnTicket(tktId, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TicketResponse> updateTicketStatus(
            @PathVariable("id") Long tktId,
            @Valid @RequestBody StatusUpdateRequest request) {
        TicketResponse response = ticketService.updateTicketStatus(tktId, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/priority")
    public ResponseEntity<TicketResponse> updateTicketPriority(
            @PathVariable("id") Long tktId,
            @Valid @RequestBody PriorityUpdateRequest request) {
        TicketResponse response = ticketService.updateTicketPriority(tktId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<TicketResponse> reopenTicket(@PathVariable("id") Long tktId) {
        TicketResponse response = ticketService.reopenTicket(tktId);
        return ResponseEntity.ok(response);
    }
    @GetMapping("/{id}/history")
    public ResponseEntity<List<TicketHistoryResponse>> getTicketHistory(@PathVariable("id") Long tktId) {
        return ResponseEntity.ok(auditService.getTicketHistory(tktId));
    }
}
