
package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.request.*;
import com.aniket.supportdesk.dto.response.*;
import com.aniket.supportdesk.entity.Users;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.service.*;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Ticket detail page and every action that can be taken on a ticket from the UI. */
@Controller
public class TicketWebController {

    private final TicketService ticketService;
    private final AssignmentService assignmentService;
    private final CommentService commentService;
    private final AttachmentService attachmentService;
    private final AuditService auditService;
    private final CategoryService categoryService;
    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;
    private final TicketWorkflowService workflowService;

    public TicketWebController(
            TicketService ticketService,
            AssignmentService assignmentService,
            CommentService commentService,
            AttachmentService attachmentService,
            AuditService auditService,
            CategoryService categoryService,
            DashboardService dashboardService,
            CurrentUserService currentUserService,
            TicketWorkflowService workflowService
    ) {
        this.ticketService = ticketService;
        this.assignmentService = assignmentService;
        this.commentService = commentService;
        this.attachmentService = attachmentService;
        this.auditService = auditService;
        this.categoryService = categoryService;
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
        this.workflowService = workflowService;
    }

    // ------------------------------------------------------------------ detail

    @GetMapping("/tickets/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Users me = currentUserService.getCurrentUser();
        TicketDetailResponse ticket = ticketService.getTicketDetails(id);

        boolean admin = me.getRole() == Roles.ADMIN;
        boolean agent = me.getRole() == Roles.AGENT;
        boolean creator = me.getId().equals(ticket.createdById());
        boolean assignee = me.getId().equals(ticket.assignedToId());

        String status = ticket.status();
        boolean finished = status.equals("RESOLVED") || status.equals("CLOSED");

        List<String> nextStatuses = (admin || (agent && assignee))
                ? workflowService.nextManualStatuses(TicketStatus.valueOf(status))
                .stream().map(Enum::name).toList()
                : List.of();

        boolean canAccept = agent
                && ((assignee && status.equals("ASSIGNED"))
                || (ticket.assignedToId() == null && status.equals("OPEN")));

        // Customer can withdraw only their own OPEN, unassigned ticket.
        boolean canWithdraw = creator
                && me.getRole() == Roles.CUSTOMER
                && status.equals("OPEN")
                && ticket.assignedToId() == null;

        model.addAttribute("ticket", ticket);
        model.addAttribute("comments", commentService.getComments(id));
        model.addAttribute("attachments", attachmentService.getTicketAttachments(id));
        model.addAttribute("history", me.getRole() == Roles.CUSTOMER
                ? List.<TicketHistoryResponse>of() : auditService.getTicketHistory(id));

        model.addAttribute("isStaff", me.getRole() != Roles.CUSTOMER);
        model.addAttribute("nextStatuses", nextStatuses);
        model.addAttribute("canEdit", creator && !finished);
        model.addAttribute("canAccept", canAccept);
        model.addAttribute("canWithdraw", canWithdraw);
        model.addAttribute("canReopen", status.equals("RESOLVED") && (creator || admin));
        model.addAttribute("canClose",
                status.equals("RESOLVED") && creator && me.getRole() == Roles.CUSTOMER);
        model.addAttribute("canRate", creator && finished && ticket.rating() == null);
        model.addAttribute("canChangePriority", (admin || (agent && assignee)) && !finished);
        model.addAttribute("canComment", !status.equals("CLOSED"));
        model.addAttribute("canAssign", admin && !finished);
        model.addAttribute("priorities", TicketPriority.values());

        if (admin && !finished) {
            model.addAttribute("agents", dashboardService.getAgentWorkload().stream()
                    .filter(AgentWorkloadResponse::active).toList());
        }

        return "tickets/detail";
    }

    // ------------------------------------------------------------------ edit

    @GetMapping("/tickets/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        TicketDetailResponse ticket = ticketService.getTicketDetails(id);

        TicketUpdateRequest form = new TicketUpdateRequest();
        form.setTitle(ticket.title());
        form.setDescription(ticket.description());
        form.setPriority(ticket.priority());
        form.setCategoryId(ticket.categoryId().intValue());

        model.addAttribute("form", form);
        model.addAttribute("ticket", ticket);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("priorities", TicketPriority.values());

        return "tickets/edit";
    }

    @PostMapping("/tickets/{id}/edit")
    public String edit(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") TicketUpdateRequest form,
            BindingResult result,
            Model model,
            RedirectAttributes ra
    ) {
        if (result.hasErrors()) {
            model.addAttribute("ticket", ticketService.getTicketDetails(id));
            model.addAttribute("categories", categoryService.getActiveCategories());
            model.addAttribute("priorities", TicketPriority.values());
            return "tickets/edit";
        }

        WebSupport.run(ra, () -> ticketService.updateOwnTicket(id, form), "Ticket updated");
        return "redirect:/tickets/" + id;
    }

    // ------------------------------------------------------------------ actions

    @PostMapping("/tickets/{id}/comments")
    public String addComment(
            @PathVariable Long id,
            @Valid @ModelAttribute CommentRequest form,
            BindingResult result,
            RedirectAttributes ra
    ) {
        if (result.hasErrors()) {
            ra.addFlashAttribute("error", WebSupport.firstError(result));
        } else {
            WebSupport.run(ra, () -> commentService.addComment(id, form), "Comment added");
        }

        return "redirect:/tickets/" + id + "#comments";
    }

    @PostMapping("/tickets/{id}/status")
    public String changeStatus(
            @PathVariable Long id,
            @RequestParam String status,
            RedirectAttributes ra
    ) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setStatus(status);

        WebSupport.run(ra, () -> ticketService.updateTicketStatus(id, request), "Status updated");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/priority")
    public String changePriority(
            @PathVariable Long id,
            @RequestParam String priority,
            RedirectAttributes ra
    ) {
        PriorityUpdateRequest request = new PriorityUpdateRequest();
        request.setPriority(priority);

        WebSupport.run(ra, () -> ticketService.updateTicketPriority(id, request), "Priority updated");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/accept")
    public String accept(@PathVariable Long id, RedirectAttributes ra) {
        WebSupport.run(
                ra,
                () -> assignmentService.acceptTicket(id),
                "You are now working on this ticket"
        );

        return "redirect:/tickets/" + id;
    }

    // Customer withdraws their own unassigned OPEN ticket.
    @PostMapping("/tickets/{id}/withdraw")
    public String withdraw(@PathVariable Long id, RedirectAttributes ra) {
        WebSupport.run(
                ra,
                () -> ticketService.withdrawTicket(id),
                "Ticket withdrawn successfully"
        );

        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/reopen")
    public String reopen(@PathVariable Long id, RedirectAttributes ra) {
        WebSupport.run(ra, () -> ticketService.reopenTicket(id), "Ticket reopened");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/close")
    public String close(@PathVariable Long id, RedirectAttributes ra) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setStatus(TicketStatus.CLOSED.name());

        WebSupport.run(
                ra,
                () -> ticketService.updateTicketStatus(id, request),
                "Ticket closed. Thank you!"
        );

        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/rating")
    public String rate(
            @PathVariable Long id,
            @Valid @ModelAttribute RatingRequest form,
            BindingResult result,
            RedirectAttributes ra
    ) {
        if (result.hasErrors()) {
            ra.addFlashAttribute("error", WebSupport.firstError(result));
        } else {
            WebSupport.run(
                    ra,
                    () -> ticketService.rateTicket(id, form),
                    "Thanks for your feedback!"
            );
        }

        return "redirect:/tickets/" + id;
    }

    // ------------------------------------------------------------------ attachments

    @PostMapping("/tickets/{id}/attachments")
    public String upload(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            RedirectAttributes ra
    ) {
        // FileStorageService reports invalid files with InvalidTicketStateException.
        WebSupport.run(ra, () -> attachmentService.uploadAttachment(id, file), "File uploaded");
        return "redirect:/tickets/" + id + "#attachments";
    }

    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        AttachmentService.DownloadedAttachment downloaded =
                attachmentService.downloadAttachment(id);

        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(downloaded.attachment().getContentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(
                                        downloaded.attachment().getOriginalFilename(),
                                        StandardCharsets.UTF_8
                                )
                                .build().toString()
                )
                .body(downloaded.resource());
    }
}
