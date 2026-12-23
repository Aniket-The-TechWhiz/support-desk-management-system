package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.AgentAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AgentAssignmentRepository extends JpaRepository<AgentAssignment, Long> {

    @Query("""
        SELECT a FROM AgentAssignment a
        WHERE a.ticket.id = :ticketId AND a.unassignedAt IS NULL
    """)
    Optional<AgentAssignment> findActiveAssignmentByTicketId(@Param("ticketId") Long ticketId);
}
