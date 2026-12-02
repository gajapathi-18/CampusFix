package com.campusfix.CampusFix.dto;

import com.campusfix.CampusFix.entity.Notification;
import java.time.LocalDateTime;

public class NotificationDTO {

    private Long id;
    private Long recipientId;
    private String recipientName;
    private String title;
    private String message;
    private String type;
    private Long relatedComplaintId;
    private boolean read;
    private LocalDateTime createdAt;

    public NotificationDTO() {
    }

    public NotificationDTO(Notification notification) {
        if (notification == null) return;
        this.id = notification.getId();
        if (notification.getRecipient() != null) {
            this.recipientId = notification.getRecipient().getId();
            this.recipientName = notification.getRecipient().getName();
        }
        this.title = notification.getTitle();
        this.message = notification.getMessage();
        this.type = notification.getType();
        this.relatedComplaintId = notification.getRelatedComplaintId();
        this.read = notification.isRead();
        this.createdAt = notification.getCreatedAt();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getRecipientId() {
        return recipientId;
    }

    public void setRecipientId(Long recipientId) {
        this.recipientId = recipientId;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Long getRelatedComplaintId() {
        return relatedComplaintId;
    }

    public void setRelatedComplaintId(Long relatedComplaintId) {
        this.relatedComplaintId = relatedComplaintId;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
