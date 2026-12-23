package com.aniket.supportdesk.util;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;

import java.time.LocalDateTime;
import java.util.Set;

/** Resolution-time targets used to flag overdue tickets. */
public final class SlaPolicy {

    /** Statuses in which a ticket still needs work. */
    public static final Set<TicketStatus> ACTIVE_STATUSES = Set.of(
            TicketStatus.OPEN, TicketStatus.ASSIGNED,
            TicketStatus.IN_PROGRESS, TicketStatus.REOPENED);

    private SlaPolicy() {
    }

    public static long hours(TicketPriority priority) {
        return switch (priority) {
            case CRITICAL -> 4;
            case HIGH -> 24;
            case MEDIUM -> 72;
            case LOW -> 120;
        };
    }

    public static LocalDateTime dueAt(Ticket ticket) {
        if (ticket.getCreatedAt() == null || ticket.getPriority() == null) {
            return null;
        }
        return ticket.getCreatedAt().plusHours(hours(ticket.getPriority()));
    }

    public static boolean isOverdue(Ticket ticket, LocalDateTime now) {
        LocalDateTime due = dueAt(ticket);
        return due != null
                && ACTIVE_STATUSES.contains(ticket.getStatus())
                && due.isBefore(now);
    }
}
