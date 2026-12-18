package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.TicketHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TicketHistoryRepository extends JpaRepository<TicketHistory, Long> {

    @Query("""
        SELECT h FROM TicketHistory h
        JOIN FETCH h.changedBy
        WHERE h.ticket.id = :ticketId
        ORDER BY h.changedAt DESC
    """)
    List<TicketHistory> findByTicketIdOrderByChangedAtDesc(@Param("ticketId") Long ticketId);
}
