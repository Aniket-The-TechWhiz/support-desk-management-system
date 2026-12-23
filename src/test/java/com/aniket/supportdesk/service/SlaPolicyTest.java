package com.aniket.supportdesk.service;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.util.SlaPolicy;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SlaPolicyTest {

    private Ticket ticket(TicketPriority priority, TicketStatus status, LocalDateTime createdAt) {
        Ticket t = new Ticket();
        t.setPriority(priority);
        t.setStatus(status);
        t.setCreatedAt(createdAt);
        return t;
    }

    @Test
    void criticalTicketBecomesOverdueAfterFourHours() {
        LocalDateTime now = LocalDateTime.now();
        assertFalse(SlaPolicy.isOverdue(ticket(TicketPriority.CRITICAL, TicketStatus.OPEN, now.minusHours(3)), now));
        assertTrue(SlaPolicy.isOverdue(ticket(TicketPriority.CRITICAL, TicketStatus.OPEN, now.minusHours(5)), now));
    }

    @Test
    void resolvedAndClosedTicketsAreNeverOverdue() {
        LocalDateTime now = LocalDateTime.now();
        assertFalse(SlaPolicy.isOverdue(ticket(TicketPriority.HIGH, TicketStatus.RESOLVED, now.minusDays(10)), now));
        assertFalse(SlaPolicy.isOverdue(ticket(TicketPriority.HIGH, TicketStatus.CLOSED, now.minusDays(10)), now));
    }

    @Test
    void dueDateUsesPriorityTarget() {
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 9, 0);
        Ticket t = ticket(TicketPriority.HIGH, TicketStatus.OPEN, created);
        assertEquals(created.plusHours(24), SlaPolicy.dueAt(t));
    }
}
