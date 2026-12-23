package com.aniket.supportdesk.service;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Object-level access rules for tickets, shared by all services. */
@Component
public class TicketAccess {

    public boolean isCreator(Users user, Ticket ticket) {
        return ticket.getCreatedBy() != null
                && ticket.getCreatedBy().getId().equals(user.getId());
    }

    public boolean isAssignee(Users user, Ticket ticket) {
        return ticket.getAssignedTo() != null
                && ticket.getAssignedTo().getId().equals(user.getId());
    }

    /**
     * ADMIN: everything. AGENT: tickets they created or are assigned to, plus the
     * unassigned queue (so they can pick work up). CUSTOMER: only their own tickets.
     */
    public boolean hasAccess(Users user, Ticket ticket) {
        if (user.getRole() == Roles.ADMIN) {
            return true;
        }
        if (user.getRole() == Roles.AGENT) {
            return isCreator(user, ticket) || isAssignee(user, ticket)
                    || ticket.getAssignedTo() == null;
        }
        return isCreator(user, ticket);
    }

    public void requireAccess(Users user, Ticket ticket, String message) {
        if (!hasAccess(user, ticket)) {
            throw new AccessDeniedException(message);
        }
    }
}
