package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.service.TicketService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }


    @PostMapping
    public ResponseEntity<TicketResponse> createTicket(@RequestBody TicketCreateRequest request){
        TicketResponse response=ticketService.createTicket(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    @GetMapping
    public ResponseEntity<List<TicketResponse>> getTickets(
            @RequestParam(required = false, defaultValue = "ALL") String type) {

        List<TicketResponse> tickets = ticketService.getAccessibleTickets(type);
        return ResponseEntity.ok(tickets);
    }
    @GetMapping("/{tkt_id}")
    public ResponseEntity<TicketResponse> getTicketDetails(@PathVariable Long tkt_id){
        TicketResponse response=ticketService.getTicketDetails(tkt_id);
        return ResponseEntity.ok().body(response);
    }
}
