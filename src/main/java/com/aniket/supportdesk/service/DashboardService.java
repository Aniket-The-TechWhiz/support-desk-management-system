package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.DashboardResponse;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DashboardService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public DashboardService(
            TicketRepository ticketRepository,
            UserRepository userRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboardStats() {
        DashboardResponse response = new DashboardResponse();

        long open = ticketRepository.countByStatus(TicketStatus.OPEN);
        long inProgress = ticketRepository.countByStatus(TicketStatus.IN_PROGRESS);
        long pending = ticketRepository.countByStatus(TicketStatus.PENDING);
        long resolved = ticketRepository.countByStatus(TicketStatus.RESOLVED);
        long closed = ticketRepository.countByStatus(TicketStatus.CLOSED);

        response.setTotalTickets(ticketRepository.count());
        response.setOpenTickets(open);
        response.setInProgressTickets(inProgress);
        response.setPendingTickets(pending);
        response.setResolvedTickets(resolved);
        response.setClosedTickets(closed);
        response.setUnassignedTickets(ticketRepository.countUnassignedTickets());

        response.setTotalAgents(userRepository.countByRole(Roles.AGENT));
        response.setActiveAgents(userRepository.countByRoleAndActiveTrue(Roles.AGENT));
        response.setTotalCustomers(userRepository.countByRole(Roles.CUSTOMER));

        Map<String, Long> byStatus = new LinkedHashMap<>();
        byStatus.put(TicketStatus.OPEN.name(), open);
        byStatus.put(TicketStatus.IN_PROGRESS.name(), inProgress);
        byStatus.put(TicketStatus.PENDING.name(), pending);
        byStatus.put(TicketStatus.RESOLVED.name(), resolved);
        byStatus.put(TicketStatus.CLOSED.name(), closed);
        response.setTicketsByStatus(byStatus);

        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (TicketPriority priority : TicketPriority.values()) {
            byPriority.put(priority.name(), ticketRepository.countByPriority(priority));
        }
        response.setTicketsByPriority(byPriority);

        return response;
    }
}
