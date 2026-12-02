package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.AssignmentDTO;
import com.campusfix.CampusFix.service.AssignmentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping("/{complaintId}/assign")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDTO assignComplaint(
            @PathVariable Long complaintId,
            @Valid @RequestBody AssignmentDTO request,
            Authentication authentication) {

        return assignmentService.assignComplaint(
                complaintId, request, authentication.getName());
    }

    @GetMapping("/{complaintId}/assignments")
    public List<AssignmentDTO> getComplaintAssignments(
            @PathVariable Long complaintId,
            Authentication authentication) {

        return assignmentService.getComplaintAssignments(
                complaintId, authentication.getName());
    }

    @GetMapping("/staff/{userId}/assignments")
    public List<AssignmentDTO> getStaffAssignments(
            @PathVariable Long userId,
            Authentication authentication) {

        return assignmentService.getStaffAssignments(
                userId, authentication.getName());
    }
}
