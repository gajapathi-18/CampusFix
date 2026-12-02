package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.StatusUpdateRequest;
import com.campusfix.CampusFix.dto.StatusHistoryResponse;
import com.campusfix.CampusFix.dto.ComplaintReopenRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.service.StatusHistoryService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class StatusHistoryController {

    private final StatusHistoryService statusHistoryService;

    public StatusHistoryController(
            StatusHistoryService statusHistoryService) {
        this.statusHistoryService = statusHistoryService;
    }

    @PatchMapping("/{complaintId}/status")
    public StatusHistoryResponse updateStatus(
            @PathVariable Long complaintId,
            @Valid @RequestBody StatusUpdateRequest request,
            Authentication authentication) {

        return statusHistoryService.updateStatus(
                complaintId, request, authentication.getName());
    }

    @PostMapping("/{complaintId}/reopen")
    public ComplaintResponse reopenComplaint(
            @PathVariable Long complaintId,
            @Valid @RequestBody ComplaintReopenRequest request,
            Authentication authentication) {
        return statusHistoryService.reopenComplaint(
                complaintId, request, authentication.getName());
    }

    @GetMapping("/{complaintId}/history")
    public List<StatusHistoryResponse> getComplaintHistory(
            @PathVariable Long complaintId,
            Authentication authentication) {

        return statusHistoryService.getComplaintHistory(
                complaintId, authentication.getName());
    }
}
