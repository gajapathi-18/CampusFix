package com.campusfix.CampusFix.dto;

import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.enums.ComplaintStatus;

import java.time.LocalDateTime;

public class SimilarComplaintResponse {

    private final Long id;
    private final String title;
    private final String category;
    private final String location;
    private final ComplaintStatus status;
    private final LocalDateTime createdAt;
    private final long supportCount;
    private final boolean supportedByCurrentUser;

    public SimilarComplaintResponse(
            Complaint complaint,
            long supportCount,
            boolean supportedByCurrentUser) {
        this.id = complaint.getId();
        this.title = complaint.getTitle();
        this.category = complaint.getCategory();
        this.location = complaint.getLocation();
        this.status = complaint.getStatus();
        this.createdAt = complaint.getCreatedAt();
        this.supportCount = supportCount;
        this.supportedByCurrentUser = supportedByCurrentUser;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getLocation() { return location; }
    public ComplaintStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getSupportCount() { return supportCount; }
    public boolean isSupportedByCurrentUser() {
        return supportedByCurrentUser;
    }
}
