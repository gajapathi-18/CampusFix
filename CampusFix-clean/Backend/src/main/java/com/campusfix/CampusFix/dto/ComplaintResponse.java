package com.campusfix.CampusFix.dto;

import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.enums.ComplaintPriority;
import com.campusfix.CampusFix.enums.ComplaintStatus;

import java.time.LocalDateTime;

public class ComplaintResponse {

    private Long id;
    private String title;
    private String description;
    private String category;
    private String location;
    private String building;
    private String floor;
    private String room;
    private ComplaintPriority priority;
    private ComplaintStatus status;
    private Long userId;
    private String userName;
    private Long departmentId;
    private String departmentName;
    private Long assignedStaffId;
    private String assignedStaffName;
    private int attachmentCount;
    private long supportCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime targetResolutionAt;
    private LocalDateTime reopenUntil;
    private boolean overdue;
    private boolean reopenAvailable;

    public ComplaintResponse() {
    }

    public ComplaintResponse(Complaint complaint) {
        this(complaint, null);
    }

    public ComplaintResponse(Complaint complaint, Assignment latestAssignment) {
        if (complaint == null) return;
        this.id = complaint.getId();
        this.title = complaint.getTitle();
        this.description = complaint.getDescription();
        this.category = complaint.getCategory();
        this.location = complaint.getLocation();
        this.building = complaint.getBuilding();
        this.floor = complaint.getFloor();
        this.room = complaint.getRoom();
        this.priority = complaint.getPriority();
        this.status = complaint.getStatus();
        this.attachmentCount = complaint.getAttachmentCount();

        if (complaint.getSubmittedBy() != null) {
            this.userId = complaint.getSubmittedBy().getId();
            this.userName = complaint.getSubmittedBy().getName();
        }

        if (complaint.getDepartment() != null) {
            this.departmentId = complaint.getDepartment().getId();
            this.departmentName = complaint.getDepartment().getName();
        }

        if (latestAssignment != null && latestAssignment.getMaintenanceUser() != null) {
            this.assignedStaffId = latestAssignment.getMaintenanceUser().getId();
            this.assignedStaffName = latestAssignment.getMaintenanceUser().getName();
        }

        this.createdAt = complaint.getCreatedAt();
        this.updatedAt = complaint.getUpdatedAt();
        this.targetResolutionAt = complaint.getResolutionDueAt();
        this.reopenUntil = complaint.getReopenUntil();
        this.overdue = isActive(complaint.getStatus())
                && this.targetResolutionAt != null
                && this.targetResolutionAt.isBefore(LocalDateTime.now());
        this.reopenAvailable = (complaint.getStatus() == ComplaintStatus.RESOLVED
                || complaint.getStatus() == ComplaintStatus.CLOSED)
                && this.reopenUntil != null
                && !this.reopenUntil.isBefore(LocalDateTime.now());
    }

    private boolean isActive(ComplaintStatus complaintStatus) {
        return complaintStatus == ComplaintStatus.SUBMITTED
                || complaintStatus == ComplaintStatus.ASSIGNED
                || complaintStatus == ComplaintStatus.IN_PROGRESS;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getBuilding() { return building; }
    public void setBuilding(String building) { this.building = building; }

    public String getFloor() { return floor; }
    public void setFloor(String floor) { this.floor = floor; }

    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }

    public ComplaintPriority getPriority() { return priority; }
    public void setPriority(ComplaintPriority priority) { this.priority = priority; }

    public ComplaintStatus getStatus() { return status; }
    public void setStatus(ComplaintStatus status) { this.status = status; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public Long getAssignedStaffId() { return assignedStaffId; }
    public void setAssignedStaffId(Long assignedStaffId) { this.assignedStaffId = assignedStaffId; }

    public String getAssignedStaffName() { return assignedStaffName; }
    public void setAssignedStaffName(String assignedStaffName) { this.assignedStaffName = assignedStaffName; }

    public int getAttachmentCount() { return attachmentCount; }
    public void setAttachmentCount(int attachmentCount) { this.attachmentCount = attachmentCount; }

    public long getSupportCount() { return supportCount; }
    public void setSupportCount(long supportCount) { this.supportCount = supportCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getTargetResolutionAt() { return targetResolutionAt; }
    public void setTargetResolutionAt(LocalDateTime targetResolutionAt) {
        this.targetResolutionAt = targetResolutionAt;
    }

    public LocalDateTime getReopenUntil() { return reopenUntil; }
    public void setReopenUntil(LocalDateTime reopenUntil) {
        this.reopenUntil = reopenUntil;
    }

    public boolean isOverdue() { return overdue; }
    public void setOverdue(boolean overdue) { this.overdue = overdue; }

    public boolean isReopenAvailable() { return reopenAvailable; }
    public void setReopenAvailable(boolean reopenAvailable) {
        this.reopenAvailable = reopenAvailable;
    }
}
