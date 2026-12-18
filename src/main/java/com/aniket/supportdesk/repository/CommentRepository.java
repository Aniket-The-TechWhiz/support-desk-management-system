package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("""
        SELECT c FROM Comment c
        JOIN FETCH c.user
        WHERE c.ticket.id = :ticketId
        ORDER BY c.createdAt ASC
    """)
    List<Comment> findAllByTicketIdOrderByCreatedAtAsc(@Param("ticketId") Long ticketId);

    @Query("""
        SELECT c FROM Comment c
        JOIN FETCH c.user
        WHERE c.ticket.id = :ticketId AND c.internalNote = false
        ORDER BY c.createdAt ASC
    """)
    List<Comment> findPublicCommentsByTicketId(@Param("ticketId") Long ticketId);
}
