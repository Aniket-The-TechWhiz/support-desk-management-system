package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.service.CurrentUserService;
import com.aniket.supportdesk.service.DashboardService;
import com.aniket.supportdesk.service.TicketService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/agent")
public class AgentWebController {

    private final DashboardService dashboardService;
    private final TicketService ticketService;
    private final CurrentUserService currentUserService;
    private final TicketListModel ticketListModel;

    public AgentWebController(DashboardService dashboardService, TicketService ticketService,
                              CurrentUserService currentUserService, TicketListModel ticketListModel) {
        this.dashboardService = dashboardService;
        this.ticketService = ticketService;
        this.currentUserService = currentUserService;
        this.ticketListModel = ticketListModel;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        TicketSearchCriteria recent = new TicketSearchCriteria();
        recent.setType("ASSIGNED");
        recent.setSize(5);

        model.addAttribute("stats", dashboardService.getAgentDashboard(currentUserService.getCurrentUser()));
        model.addAttribute("recent", ticketService.search(recent).content());
        return "agent/dashboard";
    }

    @GetMapping("/tickets")
    public String assigned(@ModelAttribute("criteria") TicketSearchCriteria criteria, Model model) {
        criteria.setType("ASSIGNED");
        return ticketListModel.populate(model, criteria, "/agent/tickets", "Assigned to me", false);
    }

    @GetMapping("/tickets/queue")
    public String queue(@ModelAttribute("criteria") TicketSearchCriteria criteria, Model model) {
        criteria.setType("UNASSIGNED");
        return ticketListModel.populate(model, criteria, "/agent/tickets/queue", "Unassigned queue", false);
    }
}
