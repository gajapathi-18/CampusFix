package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.ComplaintCommentRequest;
import com.campusfix.CampusFix.dto.ComplaintCommentResponse;
import com.campusfix.CampusFix.service.ComplaintDiscussionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints/{complaintId}/comments")
public class ComplaintDiscussionController {

    private final ComplaintDiscussionService discussionService;

    public ComplaintDiscussionController(
            ComplaintDiscussionService discussionService) {
        this.discussionService = discussionService;
    }

    @GetMapping
    public List<ComplaintCommentResponse> getComments(
            @PathVariable Long complaintId,
            Authentication authentication) {
        return discussionService.getComments(
                complaintId, authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintCommentResponse addComment(
            @PathVariable Long complaintId,
            @Valid @RequestBody ComplaintCommentRequest request,
            Authentication authentication) {
        return discussionService.addComment(
                complaintId, request, authentication.getName());
    }
}
