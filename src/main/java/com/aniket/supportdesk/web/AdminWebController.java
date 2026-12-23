package com.aniket.supportdesk.web;

import com.aniket.supportdesk.dto.request.AssignTicketRequest;
import com.aniket.supportdesk.dto.request.CategoryRequest;
import com.aniket.supportdesk.dto.request.RegisterRequest;
import com.aniket.supportdesk.dto.request.TicketSearchCriteria;
import com.aniket.supportdesk.enums.Roles;
import com.aniket.supportdesk.exception.DuplicateResourceException;
import com.aniket.supportdesk.service.*;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminWebController {

    private final DashboardService dashboardService;
    private final AssignmentService assignmentService;
    private final AuthService authService;
    private final CategoryService categoryService;
    private final UserManagementService userManagementService;
    private final TicketListModel ticketListModel;

    public AdminWebController(
            DashboardService dashboardService,
            AssignmentService assignmentService,
            AuthService authService,
            CategoryService categoryService,
            UserManagementService userManagementService,
            TicketListModel ticketListModel
    ) {
        this.dashboardService = dashboardService;
        this.assignmentService = assignmentService;
        this.authService = authService;
        this.categoryService = categoryService;
        this.userManagementService = userManagementService;
        this.ticketListModel = ticketListModel;
    }

    // ------------------------------------------------------------------ dashboard & reports

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("d", dashboardService.getDashboardStats());
        return "admin/dashboard";
    }

    @GetMapping("/reports")
    public String reports(Model model) {
        model.addAttribute("d", dashboardService.getDashboardStats());
        return "admin/reports";
    }

    // ------------------------------------------------------------------ tickets

    @GetMapping("/tickets")
    public String tickets(@ModelAttribute("criteria") TicketSearchCriteria criteria, Model model) {
        if (!"UNASSIGNED".equalsIgnoreCase(criteria.getType())) {
            criteria.setType("ALL");
        }
        return ticketListModel.populate(model, criteria, "/admin/tickets", "All tickets", true);
    }

    @PostMapping("/tickets/{id}/assign")
    public String assign(@PathVariable Long id, @RequestParam Long agentId, RedirectAttributes ra) {
        AssignTicketRequest request = new AssignTicketRequest();
        request.setAgentId(agentId);
        WebSupport.run(ra, () -> assignmentService.assignTicket(id, request), "Ticket assigned");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/reassign")
    public String reassign(@PathVariable Long id, @RequestParam Long agentId, RedirectAttributes ra) {
        AssignTicketRequest request = new AssignTicketRequest();
        request.setAgentId(agentId);
        WebSupport.run(ra, () -> assignmentService.reassignTicket(id, request), "Ticket reassigned");
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/tickets/{id}/auto-assign")
    public String autoAssign(@PathVariable Long id, RedirectAttributes ra) {
        WebSupport.run(ra, () -> assignmentService.autoAssignTicket(id),
                "Ticket assigned to the agent with the lightest workload");
        return "redirect:/tickets/" + id;
    }

    // ------------------------------------------------------------------ agents

    @GetMapping("/agents")
    public String agents(Model model) {
        model.addAttribute("form", new RegisterRequest());
        model.addAttribute("workload", dashboardService.getAgentWorkload());
        return "admin/agents";
    }

    @PostMapping("/agents")
    public String createAgent(@Valid @ModelAttribute("form") RegisterRequest form,
                              BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                authService.createAgent(form);
                ra.addFlashAttribute("success", "Agent account created");
                return "redirect:/admin/agents";
            } catch (DuplicateResourceException ex) {
                result.rejectValue("email", "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("workload", dashboardService.getAgentWorkload());
        return "admin/agents";
    }

    // ------------------------------------------------------------------ users

    @GetMapping("/users")
    public String users(@RequestParam(required = false) Roles role,
                        @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("users", userManagementService.listUsers(role, page, 15));
        model.addAttribute("role", role);
        model.addAttribute("roles", Roles.values());
        model.addAttribute("qs", role == null ? "" : "&role=" + role.name());
        return "admin/users";
    }

    @PostMapping("/users/{id}/toggle")
    public String toggleUser(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
                             RedirectAttributes ra) {
        WebSupport.run(ra, () -> userManagementService.toggleActive(id), "User status updated");
        return "redirect:/admin/users?page=" + page;
    }

    // ------------------------------------------------------------------ categories

    @GetMapping("/categories")
    public String categories(Model model) {
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("form", new CategoryRequest());
        return "admin/categories";
    }

    @PostMapping("/categories")
    public String createCategory(@Valid @ModelAttribute("form") CategoryRequest form,
                                 BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                categoryService.create(form);
                ra.addFlashAttribute("success", "Category created");
                return "redirect:/admin/categories";
            } catch (DuplicateResourceException ex) {
                result.rejectValue("name", "duplicate", ex.getMessage());
            }
        }
        model.addAttribute("categories", categoryService.getAllCategories());
        return "admin/categories";
    }

    @PostMapping("/categories/{id}")
    public String updateCategory(@PathVariable Long id,
                                 @Valid @ModelAttribute CategoryRequest form,
                                 BindingResult result, RedirectAttributes ra) {
        if (result.hasErrors()) {
            ra.addFlashAttribute("error", WebSupport.firstError(result));
        } else {
            WebSupport.run(ra, () -> categoryService.update(id, form), "Category updated");
        }
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/{id}/toggle")
    public String toggleCategory(@PathVariable Long id, RedirectAttributes ra) {
        WebSupport.run(ra, () -> categoryService.toggleActive(id), "Category status updated");
        return "redirect:/admin/categories";
    }
}
