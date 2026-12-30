package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.TicketDetailResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.util.SlaPolicy;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class TicketMapper {

    public TicketResponse toResponse(Ticket t) {
        Users creator = t.getCreatedBy();
        Users assignee = t.getAssignedTo();

        return new TicketResponse(
                t.getId(),
                t.getTicketNumber(),
                t.getTitle(),
                t.getDescription(),
                t.getPriority().name(),
                t.getStatus().name(),
                t.getCategory() != null ? t.getCategory().getId() : null,
                t.getCategory() != null ? t.getCategory().getName() : null,
                creator != null ? creator.getId() : null,
                creator != null ? fullName(creator) : null,
                assignee != null ? assignee.getId() : null,
                assignee != null ? fullName(assignee) : null,
                SlaPolicy.isOverdue(t, LocalDateTime.now()),
                t.getCreatedAt(),
                t.getUpdatedAt(),
                t.getVersion()
        );
    }

    public TicketDetailResponse toDetail(Ticket t) {
        Users creator = t.getCreatedBy();
        Users assignee = t.getAssignedTo();

        return new TicketDetailResponse(
                t.getId(),
                t.getTicketNumber(),
                t.getTitle(),
                t.getDescription(),
                t.getPriority().name(),
                t.getStatus().name(),
                t.getCategory() != null ? t.getCategory().getId() : null,
                t.getCategory() != null ? t.getCategory().getName() : null,
                creator != null ? creator.getId() : null,
                creator != null ? fullName(creator) : null,
                assignee != null ? assignee.getId() : null,
                assignee != null ? fullName(assignee) : null,
                SlaPolicy.isOverdue(t, LocalDateTime.now()),
                SlaPolicy.dueAt(t),
                t.getCreatedAt(),
                t.getUpdatedAt(),
                t.getResolvedAt(),
                t.getClosedAt(),
                t.getWithdrawnAt(),
                t.getRating(),
                t.getRatingComment(),
                t.getVersion()
        );
    }

    public String fullName(Users user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        return (first + " " + last).trim();
    }
}
