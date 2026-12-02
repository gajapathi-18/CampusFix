package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.SimilarComplaintResponse;
import com.campusfix.CampusFix.service.ComplaintSupportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintSupportController {

    private final ComplaintSupportService supportService;

    public ComplaintSupportController(ComplaintSupportService supportService) {
        this.supportService = supportService;
    }

    @GetMapping("/similar")
    public List<SimilarComplaintResponse> findSimilarReports(
            @RequestParam String category,
            @RequestParam String location,
            Authentication authentication) {
        return supportService.findSimilarReports(
                category, location, authentication.getName());
    }

    @PostMapping("/{complaintId}/support")
    public SimilarComplaintResponse supportReport(
            @PathVariable Long complaintId,
            Authentication authentication) {
        return supportService.supportReport(
                complaintId, authentication.getName());
    }
}
