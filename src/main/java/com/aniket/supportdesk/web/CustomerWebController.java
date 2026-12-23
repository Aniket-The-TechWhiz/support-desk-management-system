package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.request.TicketCreateRequest;
import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.exception.InvalidTicketStateException;
import com.aniket.supportdesk.exception.ResourceNotFoundException;
import com.aniket.supportdesk.service.CategoryService;
import com.aniket.supportdesk.service.CurrentUserService;
import com.aniket.supportdesk.service.DashboardService;
import com.aniket.supportdesk.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

/** Customer pages. "My tickets" and "New ticket" are available to every logged-in role. */
@Controller
@RequestMapping("/customer")
public class CustomerWebController {

    private final DashboardService dashboardService;
    private final TicketService ticketService;
    private final CategoryService categoryService;
    private final CurrentUserService currentUserService;
    private final TicketListModel ticketListModel;

    public CustomerWebController(DashboardService dashboardService, TicketService ticketService,
                                 CategoryService categoryService, CurrentUserService currentUserService,
                                 TicketListModel ticketListModel) {
        this.dashboardService = dashboardService;
        this.ticketService = ticketService;
        this.categoryService = categoryService;
        this.currentUserService = currentUserService;
        this.ticketListModel = ticketListModel;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        TicketSearchCriteria recent = new TicketSearchCriteria();
        recent.setType("CREATED");
        recent.setSize(5);

        model.addAttribute("stats", dashboardService.getCustomerDashboard(currentUserService.getCurrentUser()));
        model.addAttribute("recent", ticketService.search(recent).content());
        return "customer/dashboard";
    }

    @GetMapping("/tickets")
    public String myTickets(@ModelAttribute("criteria") TicketSearchCriteria criteria, Model model) {
        criteria.setType("CREATED");
        return ticketListModel.populate(model, criteria, "/customer/tickets", "My tickets", false);
    }

    @GetMapping("/tickets/new")
    public String newTicketForm(Model model) {
        TicketCreateRequest form = new TicketCreateRequest();
        form.setPriority(TicketPriority.MEDIUM.name());
        model.addAttribute("form", form);
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("priorities", TicketPriority.values());
        return "customer/ticket-form";
    }

    @PostMapping("/tickets")
    public String createTicket(@Valid @ModelAttribute("form") TicketCreateRequest form,
                               BindingResult result, Model model) {
        model.addAttribute("categories", categoryService.getActiveCategories());
        model.addAttribute("priorities", TicketPriority.values());

        if (result.hasErrors()) {
            return "customer/ticket-form";
        }
        try {
            TicketResponse created = ticketService.createTicket(form);
            return "redirect:/tickets/" + created.id();
        } catch (InvalidTicketStateException | ResourceNotFoundException ex) {
            result.rejectValue("categoryId", "invalid", ex.getMessage());
            return "customer/ticket-form";
        }
    }
}
