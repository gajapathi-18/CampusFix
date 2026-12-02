package com.campusfix.CampusFix.controller;

import com.campusfix.CampusFix.dto.ComplaintRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.dto.ComplaintAttachmentResponse;
import com.campusfix.CampusFix.service.ComplaintAttachmentService;
import com.campusfix.CampusFix.service.ComplaintService;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final ComplaintAttachmentService attachmentService;

    public ComplaintController(
            ComplaintService complaintService,
            ComplaintAttachmentService attachmentService) {
        this.complaintService = complaintService;
        this.attachmentService = attachmentService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintResponse submitComplaint(
            @Valid @RequestBody ComplaintRequest request,
            Authentication authentication) {

        return complaintService.submitComplaint(
                request, authentication.getName());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ComplaintResponse submitComplaintWithAttachments(
            @Valid @RequestPart("complaint") ComplaintRequest request,
            @RequestPart(value = "attachments", required = false)
                    List<MultipartFile> attachments,
            Authentication authentication) {

        return complaintService.submitComplaint(
                request, authentication.getName(), attachments);
    }

    @GetMapping
    public List<ComplaintResponse> getAllComplaints() {
        return complaintService.getAllComplaints();
    }

    @GetMapping("/user/{userId}")
    public List<ComplaintResponse> getComplaintsByUser(
            @PathVariable Long userId,
            Authentication authentication) {

        return complaintService.getComplaintsByUser(
                userId, authentication.getName());
    }

    @GetMapping("/{id}")
    public ComplaintResponse getComplaintById(
            @PathVariable Long id,
            Authentication authentication) {

        return complaintService.getComplaintById(id, authentication.getName());
    }

    @GetMapping("/{id}/attachments")
    public List<ComplaintAttachmentResponse> getAttachments(
            @PathVariable Long id,
            Authentication authentication) {
        complaintService.getComplaintById(id, authentication.getName());
        return attachmentService.getMetadata(id);
    }

    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> getAttachment(
            @PathVariable Long id,
            @PathVariable Long attachmentId,
            Authentication authentication) {
        complaintService.getComplaintById(id, authentication.getName());
        ComplaintAttachmentService.AttachmentContent attachment =
                attachmentService.getContent(id, attachmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .body(attachment.content());
    }
}
