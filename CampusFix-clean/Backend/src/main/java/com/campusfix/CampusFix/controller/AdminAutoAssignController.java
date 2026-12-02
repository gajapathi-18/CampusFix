package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.AssignmentDTO;
import com.campusfix.CampusFix.dto.AutoAssignSettings;
import com.campusfix.CampusFix.dto.AutoAssignSummary;
import com.campusfix.CampusFix.dto.StaffWorkloadResponse;
import com.campusfix.CampusFix.service.AutoAssignmentService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin-only endpoints (secured by the /api/admin/** rule) for automatic assignment. */
@RestController
@RequestMapping("/api/admin")
public class AdminAutoAssignController {

    private final AutoAssignmentService autoAssignmentService;

    public AdminAutoAssignController(AutoAssignmentService autoAssignmentService) {
        this.autoAssignmentService = autoAssignmentService;
    }

    @GetMapping("/auto-assign/settings")
    public AutoAssignSettings getSettings() {
        return autoAssignmentService.getSettings();
    }

    @GetMapping("/staff-workload")
    public List<StaffWorkloadResponse> getStaffWorkload() {
        return autoAssignmentService.getStaffWorkload();
    }

    @PostMapping("/complaints/auto-assign")
    public AutoAssignSummary autoAssignBacklog(Authentication authentication) {
        return autoAssignmentService.assignBacklogAsAdmin(authentication.getName());
    }

    @PostMapping("/complaints/{complaintId}/auto-assign")
    public AssignmentDTO autoAssignComplaint(
            @PathVariable Long complaintId,
            Authentication authentication) {
        return autoAssignmentService.autoAssignOne(complaintId, authentication.getName());
    }
}
