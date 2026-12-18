
package com.aniket.supportdesk.config;

import com.aniket.supportdesk.entity.*;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.repository.*;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CategoryRepository categoryRepository;
    private final TicketRepository ticketRepository;
    private final CommentRepository commentRepository;
    private final AgentAssignmentRepository agentAssignmentRepository;
    private final TicketHistoryRepository ticketHistoryRepository;
    private final NotificationRepository notificationRepository;

    public DataInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CategoryRepository categoryRepository,
            TicketRepository ticketRepository,
            CommentRepository commentRepository,
            AgentAssignmentRepository agentAssignmentRepository,
            TicketHistoryRepository ticketHistoryRepository,
            NotificationRepository notificationRepository
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.categoryRepository = categoryRepository;
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.agentAssignmentRepository = agentAssignmentRepository;
        this.ticketHistoryRepository = ticketHistoryRepository;
        this.notificationRepository = notificationRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {

        LocalDateTime now = LocalDateTime.now();

        // 1. Seed Users
        Users admin = createUserIfMissing(
                "System", "Admin", "system_admin",
                "admin@supportdesk.com", "admin@1205", Roles.ADMIN, now
        );

        Users agent1 = createUserIfMissing(
                "Rohan", "Sharma", "rohan_sharma",
                "rohan.agent@supportdesk.com", "agent@1205", Roles.AGENT, now
        );

        Users agent2 = createUserIfMissing(
                "Priya", "Patil", "priya_patil",
                "priya.agent@supportdesk.com", "agent@1205", Roles.AGENT, now
        );

        Users customer1 = createUserIfMissing(
                "Aniket", "Yelameli", "aniket_yelameli",
                "aniketyelameli@gmail.com", "aniket@1205", Roles.CUSTOMER, now
        );

        Users customer2 = createUserIfMissing(
                "Sandesh", "Yelameli", "sandesh_yelameli",
                "sandeshyelameli@gmail.com", "sandesh@1205", Roles.CUSTOMER, now
        );

        // 2. Seed Categories
        Category hardware = createCategoryIfMissing(
                "Hardware",
                "Physical devices, computers, monitors, printers, and peripherals"
        );

        Category software = createCategoryIfMissing(
                "Software",
                "Operating systems, installed applications, bugs, and software licenses"
        );

        Category network = createCategoryIfMissing(
                "Network",
                "Wi-Fi, LAN connectivity, VPN access, firewalls, and server downtime"
        );

        Category account = createCategoryIfMissing(
                "Account Access",
                "Login failures, password resets, MFA issues, and role permissions"
        );

        createCategoryIfMissing(
                "Other",
                "General IT inquiries and requests not covered by other categories"
        );

        // 3. Seed Sample Data Only When No Tickets Exist
        if (ticketRepository.count() == 0) {

            // Ticket 1: OPEN and Unassigned
            Ticket t1 = new Ticket();
            t1.setTicket_number("TKT-2026-0001");
            t1.setTitle("VPN disconnects every 10 minutes on MacBook");
            t1.setDescription(
                    "Corporate VPN drops frequently while working remotely from home."
            );
            t1.setPriority(TicketPriority.HIGH);
            t1.setStatus(TicketStatus.OPEN);
            t1.setCreated_by(customer1);
            t1.setCategory_id(network);
            t1.setCreated_at(now.minusHours(5));
            t1.setUpdated_at(now.minusHours(5));

            // Ticket 2: IN_PROGRESS and Assigned to Agent 1
            Ticket t2 = new Ticket();
            t2.setTicket_number("TKT-2026-0002");
            t2.setTitle("External monitor not detected via USB-C dock");
            t2.setDescription(
                    "Second display stays black after OS update."
            );
            t2.setPriority(TicketPriority.MEDIUM);
            t2.setStatus(TicketStatus.IN_PROGRESS);
            t2.setCreated_by(customer1);
            t2.setAssigned_to(agent1);
            t2.setCategory_id(hardware);
            t2.setCreated_at(now.minusDays(1));
            t2.setUpdated_at(now.minusHours(2));

            // Ticket 3: PENDING and Assigned to Agent 2
            Ticket t3 = new Ticket();
            t3.setTicket_number("TKT-2026-0003");
            t3.setTitle("Request IntelliJ IDEA Ultimate license renewal");
            t3.setDescription(
                    "Current IDE license expires this Friday."
            );
            t3.setPriority(TicketPriority.LOW);
            t3.setStatus(TicketStatus.PENDING);
            t3.setCreated_by(customer2);
            t3.setAssigned_to(agent2);
            t3.setCategory_id(software);
            t3.setCreated_at(now.minusDays(2));
            t3.setUpdated_at(now.minusHours(4));

            // Ticket 4: RESOLVED and Assigned to Agent 1
            Ticket t4 = new Ticket();
            t4.setTicket_number("TKT-2026-0004");
            t4.setTitle("Locked out of SSO portal after MFA phone change");
            t4.setDescription(
                    "Need MFA token reset for company email login."
            );
            t4.setPriority(TicketPriority.CRITICAL);
            t4.setStatus(TicketStatus.RESOLVED);
            t4.setCreated_by(customer2);
            t4.setAssigned_to(agent1);
            t4.setCategory_id(account);
            t4.setCreated_at(now.minusDays(3));
            t4.setUpdated_at(now.minusHours(6));
            t4.setResolved_at(now.minusHours(6));

            List<Ticket> savedTickets =
                    ticketRepository.saveAll(List.of(t1, t2, t3, t4));

            Ticket savedT2 = savedTickets.get(1);
            Ticket savedT3 = savedTickets.get(2);
            Ticket savedT4 = savedTickets.get(3);

            // 4. Seed Agent Assignments
            agentAssignmentRepository.saveAll(List.of(
                    buildAssignment(
                            savedT2, agent1, admin, now.minusHours(20)
                    ),
                    buildAssignment(
                            savedT3, agent2, admin, now.minusDays(1)
                    ),
                    buildAssignment(
                            savedT4, agent1, admin, now.minusDays(2)
                    )
            ));

            // 5. Seed Comments
            commentRepository.saveAll(List.of(
                    buildComment(
                            savedT2, agent1,
                            "Hi Aniket, please share the model number of your USB-C dock.",
                            false, now.minusHours(3)
                    ),
                    buildComment(
                            savedT2, customer1,
                            "It is a Dell WD19TBS dock.",
                            false, now.minusHours(2)
                    ),
                    buildComment(
                            savedT2, agent1,
                            "Checked firmware logs—needs DisplayLink driver v1.10.",
                            true, now.minusHours(1)
                    ),
                    buildComment(
                            savedT4, agent1,
                            "MFA has been reset. Please re-enroll on your next login.",
                            false, now.minusHours(6)
                    )
            ));

            // 6. Seed Audit History
            ticketHistoryRepository.saveAll(List.of(
                    buildHistory(
                            savedT2, admin, "assigned_to",
                            "UNASSIGNED", "Rohan Sharma", now.minusHours(20)
                    ),
                    buildHistory(
                            savedT2, admin, "status",
                            "OPEN", "IN_PROGRESS", now.minusHours(20)
                    ),
                    buildHistory(
                            savedT4, agent1, "status",
                            "IN_PROGRESS", "RESOLVED", now.minusHours(6)
                    )
            ));

            // 7. Seed Notifications
            notificationRepository.saveAll(List.of(
                    buildNotification(
                            agent1, savedT2,
                            "Ticket TKT-2026-0002 has been assigned to you",
                            false, now.minusHours(20)
                    ),
                    buildNotification(
                            customer1, savedT2,
                            "Rohan Sharma replied on your ticket TKT-2026-0002",
                            false, now.minusHours(3)
                    ),
                    buildNotification(
                            customer2, savedT4,
                            "Rohan Sharma resolved your ticket TKT-2026-0004",
                            false, now.minusHours(6)
                    )
            ));

            System.out.println(
                    "Sample tickets, assignments, comments, history, and notifications seeded."
            );
        }
    }

    // Helper: Create User if Missing
    private Users createUserIfMissing(
            String firstName,
            String lastName,
            String userName,
            String email,
            String rawPassword,
            Roles role,
            LocalDateTime now
    ) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            Users user = new Users(
                    null,
                    firstName,
                    lastName,
                    userName,
                    email,
                    passwordEncoder.encode(rawPassword),
                    role,
                    true,
                    now,
                    now
            );

            return userRepository.save(user);
        });
    }

    // Helper: Create Category if Missing
    private Category createCategoryIfMissing(
            String name,
            String description
    ) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() ->
                        categoryRepository.save(
                                new Category(null, name, description, true)
                        )
                );
    }

    // Helper: Build Agent Assignment
    private AgentAssignment buildAssignment(
            Ticket ticket,
            Users agent,
            Users assignedBy,
            LocalDateTime assignedAt
    ) {
        AgentAssignment assignment = new AgentAssignment();
        assignment.setTicket(ticket);
        assignment.setAgent(agent);
        assignment.setAssignedBy(assignedBy);
        assignment.setAssignedAt(assignedAt);

        return assignment;
    }

    // Helper: Build Comment
    private Comment buildComment(
            Ticket ticket,
            Users user,
            String message,
            boolean internalNote,
            LocalDateTime createdAt
    ) {
        Comment comment = new Comment();
        comment.setTicket(ticket);
        comment.setUser(user);
        comment.setMessage(message);
        comment.setInternalNote(internalNote);
        comment.setCreatedAt(createdAt);

        return comment;
    }

    // Helper: Build Ticket History
    private TicketHistory buildHistory(
            Ticket ticket,
            Users changedBy,
            String field,
            String oldValue,
            String newValue,
            LocalDateTime changedAt
    ) {
        TicketHistory history = new TicketHistory();
        history.setTicket(ticket);
        history.setChangedBy(changedBy);
        history.setFieldName(field);
        history.setOldValue(oldValue);
        history.setNewValue(newValue);
        history.setChangedAt(changedAt);

        return history;
    }

    // Helper: Build Notification
    private Notification buildNotification(
            Users user,
            Ticket ticket,
            String message,
            boolean read,
            LocalDateTime createdAt
    ) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setTicket(ticket);
        notification.setMessage(message);
        notification.setRead(read);
        notification.setCreatedAt(createdAt);

        return notification;
    }
}
