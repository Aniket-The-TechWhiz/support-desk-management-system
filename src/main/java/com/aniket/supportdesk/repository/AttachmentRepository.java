package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    @Query("""
        SELECT a FROM Attachment a
        JOIN FETCH a.uploadedBy
        WHERE a.ticket.id = :ticketId
        ORDER BY a.createdAt DESC
    """)
    List<Attachment> findAllByTicketId(@Param("ticketId") Long ticketId);

    @Query("""
        SELECT a FROM Attachment a
        JOIN FETCH a.ticket t
        JOIN FETCH t.created_by
        LEFT JOIN FETCH t.assigned_to
        WHERE a.id = :id
    """)
    Optional<Attachment> findByIdWithTicket(@Param("id") Long id);
}
