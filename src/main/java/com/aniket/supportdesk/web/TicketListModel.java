package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.dto.response.PageResponse;
import com.aniket.supportdesk.dto.response.TicketResponse;
import com.aniket.supportdesk.enums.TicketPriority;
import com.aniket.supportdesk.enums.TicketStatus;
import com.aniket.supportdesk.service.CategoryService;
import com.aniket.supportdesk.service.TicketService;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** Fills the model for the shared ticket list template (tickets/list.html). */
@Component
public class TicketListModel {

    private final TicketService ticketService;
    private final CategoryService categoryService;

    public TicketListModel(TicketService ticketService, CategoryService categoryService) {
        this.ticketService = ticketService;
        this.categoryService = categoryService;
    }

    public String populate(Model model, TicketSearchCriteria criteria, String basePath,
                           String title, boolean adminFilters) {
        PageResponse<TicketResponse> page = ticketService.search(criteria);

        model.addAttribute("page", page);
        model.addAttribute("criteria", criteria);
        model.addAttribute("qs", criteria.queryString());
        model.addAttribute("basePath", basePath);
        model.addAttribute("pageTitle", title);
        model.addAttribute("adminFilters", adminFilters);
        model.addAttribute("statuses", TicketStatus.values());
        model.addAttribute("priorities", TicketPriority.values());
        model.addAttribute("categories", categoryService.getAllCategories());
        return "tickets/list";
    }
}
