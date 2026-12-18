package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Ticket;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketRepository
        extends JpaRepository<Ticket, Long> {
    // Tickets created by ANY user (Customer, Agent, or Admin)
    @Query("""
        SELECT t FROM Ticket t
        WHERE t.created_by.id = :userId
        ORDER BY t.created_at DESC
    """)
    List<Ticket> findCreatedByUser(@Param("userId") Long userId);

    // Tickets assigned to an Agent
    @Query("""
        SELECT t FROM Ticket t
        WHERE t.assigned_to.id = :userId
        ORDER BY t.created_at DESC
    """)
    List<Ticket> findAssignedToUser(@Param("userId") Long userId);

    // Agent default: both assigned to them OR created by them
    @Query("""
        SELECT t FROM Ticket t
        WHERE t.assigned_to.id = :userId OR t.created_by.id = :userId
        ORDER BY t.created_at DESC
    """)
    List<Ticket> findAgentAccessibleTickets(@Param("userId") Long userId);

    // Admin default: all tickets
    @Query("""
        SELECT t FROM Ticket t
        ORDER BY t.created_at DESC
    """)
    List<Ticket> findAllOrderByCreatedAtDesc();

    @Query("""
    SELECT t FROM Ticket t
    JOIN FETCH t.created_by
    LEFT JOIN FETCH t.assigned_to
    JOIN FETCH t.category_id
    WHERE t.id = :id
""")
    Optional<Ticket> findByIdWithDetails(@Param("id") Long id);

    long countByStatus(TicketStatus status);

    long countByPriority(TicketPriority priority);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.assigned_to IS NULL")
    long countUnassignedTickets();
}