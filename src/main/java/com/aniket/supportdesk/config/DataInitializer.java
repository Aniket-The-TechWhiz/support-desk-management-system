package com.aniket.supportdesk.config;

import com.aniket.supportdesk.entity.*;
import com.aniket.supportdesk.enums.NotificationType;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Seeds demo users, categories and sample tickets on first startup (idempotent). */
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

        // ---- users ----
        Users admin = createUserIfMissing("System", "Admin", "system_admin",
                "admin@supportdesk.com", "admin@1205", Roles.ADMIN, now);
        Users agent1 = createUserIfMissing("Rohan", "Sharma", "rohan_sharma",
                "rohan.agent@supportdesk.com", "agent@1205", Roles.AGENT, now);
        Users agent2 = createUserIfMissing("Priya", "Patil", "priya_patil",
                "priya.agent@supportdesk.com", "agent@1205", Roles.AGENT, now);
        Users customer1 = createUserIfMissing("Aniket", "Yelameli", "aniket_yelameli",
                "aniketyelameli@gmail.com", "aniket@1205", Roles.CUSTOMER, now);
        Users customer2 = createUserIfMissing("Sandesh", "Yelameli", "sandesh_yelameli",
                "sandeshyelameli@gmail.com", "sandesh@1205", Roles.CUSTOMER, now);

        // ---- categories ----
        Category hardware = createCategoryIfMissing("Hardware", "Laptops, desktops, printers and peripherals");
        Category software = createCategoryIfMissing("Software", "Application installation, licences and errors");
        Category network = createCategoryIfMissing("Network", "Wi-Fi, VPN and connectivity problems");
        Category access = createCategoryIfMissing("Account Access", "Passwords, logins and permissions");
        createCategoryIfMissing("Other", "Anything that does not fit the categories above");

        // ---- sample tickets (only on an empty database) ----
        if (ticketRepository.count() > 0) {
            return;
        }

        // 1. OPEN, unassigned
        Ticket t1 = saveTicket("Laptop battery drains very quickly",
                "My laptop battery drops from 100% to 20% in under an hour, even when idle.",
                TicketPriority.MEDIUM, TicketStatus.OPEN, customer1, null, hardware, now.minusHours(5));

        // 2. IN_PROGRESS with agent1
        Ticket t2 = saveTicket("Unable to connect to office Wi-Fi",
                "Since this morning my laptop cannot join the office Wi-Fi network. Other devices work fine.",
                TicketPriority.HIGH, TicketStatus.IN_PROGRESS, customer1, agent1, network, now.minusHours(20));

        // 3. ASSIGNED to agent2, waiting to be accepted
        Ticket t3 = saveTicket("Cannot install the VPN client",
                "The VPN installer fails with error 1603. I need remote access for tomorrow.",
                TicketPriority.HIGH, TicketStatus.ASSIGNED, customer2, agent2, software, now.minusHours(3));

        // 4. RESOLVED (customer has not rated yet)
        Ticket t4 = saveTicket("Password reset link is not working",
                "The password reset email arrives, but the link says it has expired.",
                TicketPriority.LOW, TicketStatus.RESOLVED, customer2, agent1, access, now.minusDays(3));
        t4.setResolvedAt(now.minusDays(2).minusHours(6));

        // 5. CLOSED and rated
        Ticket t5 = saveTicket("Printer on floor 2 is offline",
                "Nobody on the second floor can print since Monday.",
                TicketPriority.MEDIUM, TicketStatus.CLOSED, customer1, agent2, hardware, now.minusDays(6));
        t5.setResolvedAt(now.minusDays(5).minusHours(2));
        t5.setClosedAt(now.minusDays(4));
        t5.setRating(5);
        t5.setRatingComment("Quick fix, thank you!");

        // 6. CRITICAL, unassigned and already past its SLA (shows up as overdue)
        Ticket t6 = saveTicket("Shared drive is not accessible for the whole team",
                "The finance team cannot open the shared drive and month-end closing is blocked.",
                TicketPriority.CRITICAL, TicketStatus.OPEN, customer2, null, network, now.minusHours(9));

        for (Ticket t : new Ticket[]{t1, t2, t3, t4, t5, t6}) {
            t.setTicketNumber(String.format("SD-%d-%05d", now.getYear(), t.getId()));
        }
        ticketRepository.saveAll(java.util.List.of(t1, t2, t3, t4, t5, t6));

        // ---- assignment history ----
        agentAssignmentRepository.saveAll(java.util.List.of(
                assignment(t2, agent1, admin, t2.getCreatedAt().plusHours(1)),
                assignment(t3, agent2, admin, now.minusHours(2)),
                assignment(t4, agent1, admin, t4.getCreatedAt().plusHours(2)),
                assignment(t5, agent2, admin, t5.getCreatedAt().plusHours(1))));

        // ---- comments ----
        commentRepository.saveAll(java.util.List.of(
                comment(t2, customer1, "Rebooting the laptop did not help.", false, now.minusHours(19)),
                comment(t2, agent1, "Please share your Wi-Fi adapter model. I am checking the access point logs.",
                        false, now.minusHours(18)),
                comment(t2, agent1, "Looks like a stale DHCP lease for this MAC address. Clearing it.",
                        true, now.minusHours(17)),
                comment(t4, agent1, "I regenerated your reset link. Please try again and let me know.",
                        false, now.minusDays(2).minusHours(6))));

        // ---- history ----
        ticketHistoryRepository.saveAll(java.util.List.of(
                history(t1, customer1, "ticket", null, "CREATED", t1.getCreatedAt()),
                history(t2, customer1, "ticket", null, "CREATED", t2.getCreatedAt()),
                history(t2, admin, "assigned_to", null, "Rohan Sharma", t2.getCreatedAt().plusHours(1)),
                history(t2, admin, "status", "OPEN", "ASSIGNED", t2.getCreatedAt().plusHours(1)),
                history(t2, agent1, "status", "ASSIGNED", "IN_PROGRESS", t2.getCreatedAt().plusHours(2)),
                history(t3, customer2, "ticket", null, "CREATED", t3.getCreatedAt()),
                history(t3, admin, "assigned_to", null, "Priya Patil", now.minusHours(2)),
                history(t3, admin, "status", "OPEN", "ASSIGNED", now.minusHours(2)),
                history(t4, agent1, "status", "IN_PROGRESS", "RESOLVED", t4.getResolvedAt())));

        // ---- notifications ----
        notificationRepository.saveAll(java.util.List.of(
                notification(agent2, t3, NotificationType.TICKET_ASSIGNED,
                        "Ticket " + t3.getTicketNumber() + " was assigned to you", false, now.minusHours(2)),
                notification(customer1, t2, NotificationType.NEW_COMMENT,
                        "Rohan Sharma commented on " + t2.getTicketNumber(), false, now.minusHours(18)),
                notification(customer2, t4, NotificationType.TICKET_RESOLVED,
                        "Ticket " + t4.getTicketNumber() + " moved from IN_PROGRESS to RESOLVED",
                        false, t4.getResolvedAt()),
                notification(admin, t6, NotificationType.TICKET_CREATED,
                        "New ticket " + t6.getTicketNumber() + " from Sandesh Yelameli", false, now.minusHours(9)),
                notification(admin, t1, NotificationType.TICKET_CREATED,
                        "New ticket " + t1.getTicketNumber() + " from Aniket Yelameli", true, now.minusHours(5))));
    }

    // ------------------------------------------------------------------ helpers

    private Users createUserIfMissing(String firstName, String lastName, String userName,
                                      String email, String rawPassword, Roles role, LocalDateTime now) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            Users user = new Users();
            user.setFirstName(firstName);
            user.setLastName(lastName);
            user.setUserName(userName);
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(rawPassword));
            user.setRole(role);
            user.setActive(true);
            user.setCreatedAt(now);
            user.setUpdatedAt(now);
            return userRepository.save(user);
        });
    }

    private Category createCategoryIfMissing(String name, String description) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> categoryRepository.save(new Category(null, name, description, true)));
    }

    private Ticket saveTicket(String title, String description, TicketPriority priority, TicketStatus status,
                              Users createdBy, Users assignedTo, Category category, LocalDateTime createdAt) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription(description);
        ticket.setPriority(priority);
        ticket.setStatus(status);
        ticket.setCreatedBy(createdBy);
        ticket.setAssignedTo(assignedTo);
        ticket.setCategory(category);
        ticket.setCreatedAt(createdAt);
        ticket.setUpdatedAt(createdAt);
        return ticketRepository.save(ticket);
    }

    private AgentAssignment assignment(Ticket ticket, Users agent, Users assignedBy, LocalDateTime at) {
        AgentAssignment a = new AgentAssignment();
        a.setTicket(ticket);
        a.setAgent(agent);
        a.setAssignedBy(assignedBy);
        a.setAssignedAt(at);
        return a;
    }

    private Comment comment(Ticket ticket, Users user, String message, boolean internal, LocalDateTime at) {
        Comment c = new Comment();
        c.setTicket(ticket);
        c.setUser(user);
        c.setMessage(message);
        c.setInternalNote(internal);
        c.setCreatedAt(at);
        return c;
    }

    private TicketHistory history(Ticket ticket, Users by, String field, String oldValue,
                                  String newValue, LocalDateTime at) {
        TicketHistory h = new TicketHistory();
        h.setTicket(ticket);
        h.setChangedBy(by);
        h.setFieldName(field);
        h.setOldValue(oldValue);
        h.setNewValue(newValue);
        h.setChangedAt(at);
        return h;
    }

    private Notification notification(Users user, Ticket ticket, NotificationType type,
                                      String message, boolean read, LocalDateTime at) {
        Notification n = new Notification();
        n.setUser(user);
        n.setTicket(ticket);
        n.setType(type);
        n.setMessage(message);
        n.setRead(read);
        n.setCreatedAt(at);
        return n;
    }
}
