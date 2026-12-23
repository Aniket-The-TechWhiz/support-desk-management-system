package com.aniket.supportdesk.util;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Reusable JPA Specifications for ticket searching. A null predicate means "no restriction". */
public final class TicketSpecs {

    private TicketSpecs() {
    }

    /** Fetch the associations needed by the mapper (skipped for count queries). */
    public static Specification<Ticket> fetchAssociations() {
        return (root, query, cb) -> {
            Class<?> type = query.getResultType();
            if (type != Long.class && type != long.class) {
                root.fetch("createdBy", JoinType.LEFT);
                root.fetch("assignedTo", JoinType.LEFT);
                root.fetch("category", JoinType.LEFT);
            }
            return null;
        };
    }

    public static Specification<Ticket> status(TicketStatus s) {
        return (r, q, cb) -> s == null ? null : cb.equal(r.get("status"), s);
    }

    public static Specification<Ticket> priority(TicketPriority p) {
        return (r, q, cb) -> p == null ? null : cb.equal(r.get("priority"), p);
    }

    public static Specification<Ticket> category(Long categoryId) {
        return (r, q, cb) -> categoryId == null ? null
                : cb.equal(r.get("category").get("id"), categoryId);
    }

    public static Specification<Ticket> text(String text) {
        return (r, q, cb) -> {
            if (text == null || text.isBlank()) {
                return null;
            }
            String like = "%" + text.trim().toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(r.<String>get("title")), like),
                    cb.like(cb.lower(r.<String>get("ticketNumber")), like));
        };
    }

    public static Specification<Ticket> createdBy(Long userId) {
        return (r, q, cb) -> cb.equal(r.get("createdBy").get("id"), userId);
    }

    public static Specification<Ticket> assignedTo(Long userId) {
        return (r, q, cb) -> cb.equal(r.get("assignedTo").get("id"), userId);
    }

    /** Unassigned tickets that are still waiting for an agent. */
    public static Specification<Ticket> unassignedQueue() {
        return (r, q, cb) -> cb.and(
                cb.isNull(r.get("assignedTo")),
                cb.equal(r.get("status"), TicketStatus.OPEN));
    }

    /** Active tickets older than the SLA of their priority. */
    public static Specification<Ticket> overdue(LocalDateTime now) {
        return (r, q, cb) -> {
            List<Predicate> perPriority = new ArrayList<>();
            for (TicketPriority p : TicketPriority.values()) {
                perPriority.add(cb.and(
                        cb.equal(r.get("priority"), p),
                        cb.lessThan(r.<LocalDateTime>get("createdAt"),
                                now.minusHours(SlaPolicy.hours(p)))));
            }
            return cb.and(
                    r.get("status").in(SlaPolicy.ACTIVE_STATUSES),
                    cb.or(perPriority.toArray(new Predicate[0])));
        };
    }

    /** Role-based visibility: the single place that decides which tickets a user may list. */
    public static Specification<Ticket> visibleTo(Users user) {
        return switch (user.getRole()) {
            case ADMIN -> (r, q, cb) -> null;
            case AGENT -> (r, q, cb) -> cb.or(
                    cb.equal(r.get("assignedTo").get("id"), user.getId()),
                    cb.equal(r.get("createdBy").get("id"), user.getId()));
            case CUSTOMER -> createdBy(user.getId());
        };
    }
}
