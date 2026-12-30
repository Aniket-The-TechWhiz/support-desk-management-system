package com.aniket.supportdesk.service;

import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for the ticket lifecycle:
 * OPEN -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED,
 * with RESOLVED -> REOPENED -> IN_PROGRESS and OPEN -> WITHDRAWN.
 */
@Service
public class TicketWorkflowService {

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED = Map.of(
            TicketStatus.OPEN, Set.of(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS, TicketStatus.WITHDRAWN),
            TicketStatus.ASSIGNED, Set.of(TicketStatus.IN_PROGRESS, TicketStatus.OPEN),
            TicketStatus.IN_PROGRESS, Set.of(TicketStatus.RESOLVED),
            TicketStatus.RESOLVED, Set.of(TicketStatus.CLOSED, TicketStatus.REOPENED),
            TicketStatus.REOPENED, Set.of(TicketStatus.IN_PROGRESS),
            TicketStatus.CLOSED, Set.of(),
            TicketStatus.WITHDRAWN, Set.of());

    /**
     * Statuses that can be requested through the "change status" action.
     * ASSIGNED is set by the assignment flow, REOPENED by reopen, and WITHDRAWN by withdraw.
     */
    private static final Set<TicketStatus> MANUAL_TARGETS = Set.of(
            TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED, TicketStatus.CLOSED);

    public void validate(TicketStatus from, TicketStatus to) {
        if (from == to) {
            throw new InvalidTicketStateException("Ticket is already in " + from + " status");
        }
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw new InvalidTicketStateException(
                    "Cannot move ticket from " + from + " to " + to);
        }
    }

    public void validateManualChange(TicketStatus from, TicketStatus to) {
        if (!MANUAL_TARGETS.contains(to)) {
            throw new InvalidTicketStateException(
                    to + " is set automatically (use the assign, reopen, or withdraw action instead)");
        }
        validate(from, to);
    }

    /** Statuses a staff member may currently move the ticket to by hand. */
    public List<TicketStatus> nextManualStatuses(TicketStatus from) {
        return ALLOWED.getOrDefault(from, Set.of()).stream()
                .filter(MANUAL_TARGETS::contains)
                .sorted(Comparator.comparingInt(Enum::ordinal))
                .toList();
    }
}
