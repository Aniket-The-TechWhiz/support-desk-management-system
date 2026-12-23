package com.aniket.supportdesk.controller;

import com.aniket.supportdesk.dto.response.AgentDashboardResponse;
import com.aniket.supportdesk.service.CurrentUserService;
import com.aniket.supportdesk.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent")
@PreAuthorize("hasRole('AGENT')")
public class AgentController {

    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;

    public AgentController(DashboardService dashboardService, CurrentUserService currentUserService) {
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
    }

    /** Personal performance statistics of the logged-in agent. */
    @GetMapping("/performance")
    public ResponseEntity<AgentDashboardResponse> getPerformance() {
        return ResponseEntity.ok(dashboardService.getAgentDashboard(currentUserService.getCurrentUser()));
    }
}
