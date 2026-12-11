package com.aniket.supportdesk.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_history")
public class TicketHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by", nullable = false)
    private Users changedBy;

    @Column(nullable = false, length = 50)
    private String fieldName;

    @Column(length = 255)
    private String oldValue;

    @Column(length = 255)
    private String newValue;

    private LocalDateTime changedAt;
}
