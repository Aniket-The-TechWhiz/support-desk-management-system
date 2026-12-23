package com.aniket.supportdesk.service;

import com.aniket.supportdesk.dto.response.*;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.repository.TicketRepository;
import com.aniket.supportdesk.repository.UserRepository;
import com.aniket.supportdesk.util.SlaPolicy;
import com.aniket.supportdesk.util.TicketSpecs;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DashboardService {

    private static final Set<TicketStatus> DONE = Set.of(TicketStatus.RESOLVED, TicketStatus.CLOSED);

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketMapper mapper;

    public DashboardService(TicketRepository ticketRepository, UserRepository userRepository, TicketMapper mapper) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public DashboardResponse getDashboardStats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (TicketStatus s : TicketStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        long total = 0;
        for (Object[] row : ticketRepository.countGroupedByStatus()) {
            long count = (Long) row[1];
            byStatus.put(((TicketStatus) row[0]).name(), count);
            total += count;
        }

        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (TicketPriority p : TicketPriority.values()) {
            byPriority.put(p.name(), 0L);
        }
        for (Object[] row : ticketRepository.countGroupedByPriority()) {
            byPriority.put(((TicketPriority) row[0]).name(), (Long) row[1]);
        }

        long overdue = ticketRepository.count(TicketSpecs.overdue(LocalDateTime.now()));

        return new DashboardResponse(
                total,
                byStatus.get("OPEN"),
                byStatus.get("ASSIGNED"),
                byStatus.get("IN_PROGRESS"),
                byStatus.get("RESOLVED"),
                byStatus.get("CLOSED"),
                byStatus.get("REOPENED"),
                ticketRepository.countUnassignedTickets(),
                overdue,
                userRepository.countByRole(Roles.AGENT),
                userRepository.countByRoleAndActiveTrue(Roles.AGENT),
                userRepository.countByRole(Roles.CUSTOMER),
                averageHours(ticketRepository.findResolutionTimes()),
                byStatus,
                byPriority,
                getAgentWorkload()
        );
    }

    @Transactional(readOnly = true)
    public List<AgentWorkloadResponse> getAgentWorkload() {
        Map<Long, Long> active = toCountMap(ticketRepository.countByAgentAndStatuses(SlaPolicy.ACTIVE_STATUSES));
        Map<Long, Long> done = toCountMap(ticketRepository.countByAgentAndStatuses(DONE));

        Map<Long, Double> ratings = new HashMap<>();
        for (Object[] row : ticketRepository.averageRatingByAgent()) {
            ratings.put((Long) row[0], round1((Double) row[1]));
        }

        Map<Long, List<Object[]>> times = new HashMap<>();
        for (Object[] row : ticketRepository.findResolutionTimesByAgent()) {
            times.computeIfAbsent((Long) row[0], k -> new ArrayList<>())
                    .add(new Object[]{row[1], row[2]});
        }

        List<AgentWorkloadResponse> result = new ArrayList<>();
        for (Users agent : userRepository.findByRole(Roles.AGENT)) {
            result.add(new AgentWorkloadResponse(
                    agent.getId(),
                    mapper.fullName(agent),
                    agent.getEmail(),
                    Boolean.TRUE.equals(agent.getActive()),
                    active.getOrDefault(agent.getId(), 0L),
                    done.getOrDefault(agent.getId(), 0L),
                    averageHours(times.getOrDefault(agent.getId(), List.of())),
                    ratings.get(agent.getId())
            ));
        }
        result.sort(Comparator.comparing(AgentWorkloadResponse::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    // ------------------------------------------------------------------ agent

    @Transactional(readOnly = true)
    public AgentDashboardResponse getAgentDashboard(Users agent) {
        Long id = agent.getId();
        return new AgentDashboardResponse(
                ticketRepository.countByAssigneeAndStatuses(id, SlaPolicy.ACTIVE_STATUSES),
                ticketRepository.countByAssigneeAndStatuses(id, Set.of(TicketStatus.ASSIGNED)),
                ticketRepository.countByAssigneeStatusesAndPriorities(
                        id, SlaPolicy.ACTIVE_STATUSES, Set.of(TicketPriority.HIGH, TicketPriority.CRITICAL)),
                ticketRepository.countByAssigneeAndStatuses(id, DONE),
                ticketRepository.count(TicketSpecs.unassignedQueue()),
                averageHours(ticketRepository.findResolutionTimesForAgent(id)),
                round1(ticketRepository.averageRatingForAgent(id))
        );
    }

    // ------------------------------------------------------------------ customer

    @Transactional(readOnly = true)
    public CustomerDashboardResponse getCustomerDashboard(Users customer) {
        Long id = customer.getId();
        return new CustomerDashboardResponse(
                ticketRepository.countByCreator(id),
                ticketRepository.countByCreatorAndStatuses(id, SlaPolicy.ACTIVE_STATUSES),
                ticketRepository.countByCreatorAndStatuses(id, DONE),
                ticketRepository.countByCreatorAndStatuses(id, Set.of(TicketStatus.RESOLVED))
        );
    }

    // ------------------------------------------------------------------ helpers

    private Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }

    /** Average of (resolvedAt - createdAt) in hours; rows are [createdAt, resolvedAt]. */
    private Double averageHours(List<Object[]> rows) {
        if (rows.isEmpty()) {
            return null;
        }
        double totalMinutes = 0;
        for (Object[] row : rows) {
            totalMinutes += Duration.between((LocalDateTime) row[0], (LocalDateTime) row[1]).toMinutes();
        }
        return round1(totalMinutes / rows.size() / 60.0);
    }

    private Double round1(Double value) {
        return value == null ? null : Math.round(value * 10.0) / 10.0;
    }
}
