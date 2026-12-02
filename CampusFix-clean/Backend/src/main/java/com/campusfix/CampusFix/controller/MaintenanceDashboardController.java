package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.dto.MaintenanceDashboardResponse;
import com.campusfix.CampusFix.service.MaintenanceDashboardService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceDashboardController {

    private final MaintenanceDashboardService maintenanceDashboardService;

    public MaintenanceDashboardController(
            MaintenanceDashboardService maintenanceDashboardService) {

        this.maintenanceDashboardService =
                maintenanceDashboardService;
    }

    @GetMapping("/{staffId}/dashboard")
    public MaintenanceDashboardResponse getDashboard(
            @PathVariable Long staffId,
            Authentication authentication) {

        return maintenanceDashboardService.getDashboard(
                staffId, authentication.getName());
    }

    @GetMapping("/{staffId}/tasks")
    public List<ComplaintResponse> getAssignedTasks(
            @PathVariable Long staffId,
            Authentication authentication) {

        return maintenanceDashboardService.getAssignedTasks(
                staffId, authentication.getName());
    }
}
