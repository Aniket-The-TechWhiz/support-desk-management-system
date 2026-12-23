package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketRepository
        extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    @Query("""
        SELECT t FROM Ticket t
        JOIN FETCH t.createdBy
        LEFT JOIN FETCH t.assignedTo
        JOIN FETCH t.category
        WHERE t.id = :id
    """)
    Optional<Ticket> findByIdWithDetails(@Param("id") Long id);

    @Query("SELECT t.status, COUNT(t) FROM Ticket t GROUP BY t.status")
    List<Object[]> countGroupedByStatus();

    @Query("SELECT t.priority, COUNT(t) FROM Ticket t GROUP BY t.priority")
    List<Object[]> countGroupedByPriority();

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.assignedTo IS NULL")
    long countUnassignedTickets();

    // [agentId, count] for the given statuses
    @Query("""
        SELECT t.assignedTo.id, COUNT(t) FROM Ticket t
        WHERE t.assignedTo IS NOT NULL AND t.status IN :statuses
        GROUP BY t.assignedTo.id
    """)
    List<Object[]> countByAgentAndStatuses(@Param("statuses") Collection<TicketStatus> statuses);

    // [agentId, average rating]
    @Query("""
        SELECT t.assignedTo.id, AVG(t.rating) FROM Ticket t
        WHERE t.rating IS NOT NULL AND t.assignedTo IS NOT NULL
        GROUP BY t.assignedTo.id
    """)
    List<Object[]> averageRatingByAgent();

    // [createdAt, resolvedAt] for every resolved ticket
    @Query("SELECT t.createdAt, t.resolvedAt FROM Ticket t WHERE t.resolvedAt IS NOT NULL")
    List<Object[]> findResolutionTimes();

    // [agentId, createdAt, resolvedAt]
    @Query("""
        SELECT t.assignedTo.id, t.createdAt, t.resolvedAt FROM Ticket t
        WHERE t.resolvedAt IS NOT NULL AND t.assignedTo IS NOT NULL
    """)
    List<Object[]> findResolutionTimesByAgent();

    @Query("""
        SELECT COUNT(t) FROM Ticket t
        WHERE t.createdBy.id = :userId AND t.status IN :statuses
    """)
    long countByCreatorAndStatuses(@Param("userId") Long userId,
                                   @Param("statuses") Collection<TicketStatus> statuses);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.createdBy.id = :userId")
    long countByCreator(@Param("userId") Long userId);

    @Query("""
        SELECT COUNT(t) FROM Ticket t
        WHERE t.assignedTo.id = :agentId AND t.status IN :statuses
    """)
    long countByAssigneeAndStatuses(@Param("agentId") Long agentId,
                                    @Param("statuses") Collection<TicketStatus> statuses);

    @Query("""
        SELECT COUNT(t) FROM Ticket t
        WHERE t.assignedTo.id = :agentId AND t.status IN :statuses AND t.priority IN :priorities
    """)
    long countByAssigneeStatusesAndPriorities(
            @Param("agentId") Long agentId,
            @Param("statuses") Collection<TicketStatus> statuses,
            @Param("priorities") Collection<com.aniket.supportdesk.enums.TicketPriority> priorities);

    @Query("""
        SELECT t.createdAt, t.resolvedAt FROM Ticket t
        WHERE t.resolvedAt IS NOT NULL AND t.assignedTo.id = :agentId
    """)
    List<Object[]> findResolutionTimesForAgent(@Param("agentId") Long agentId);

    @Query("""
        SELECT AVG(t.rating) FROM Ticket t
        WHERE t.rating IS NOT NULL AND t.assignedTo.id = :agentId
    """)
    Double averageRatingForAgent(@Param("agentId") Long agentId);
}
