package com.aniket.supportdesk.repository;

import com.aniket.supportdesk.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("""
        SELECT n FROM Notification n
        JOIN FETCH n.ticket
        WHERE n.user.id = :userId
        ORDER BY n.createdAt DESC
    """)
    List<Notification> findAllByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("""
        SELECT n FROM Notification n
        JOIN FETCH n.ticket
        WHERE n.id = :id
    """)
    Optional<Notification> findByIdWithTicket(@Param("id") Long id);

    @Query("""
        SELECT COUNT(n) FROM Notification n
        WHERE n.user.id = :userId AND n.read = false
    """)
    long countUnreadByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("""
        UPDATE Notification n
        SET n.read = true
        WHERE n.user.id = :userId AND n.read = false
    """)
    int markAllAsReadByUserId(@Param("userId") Long userId);
}
