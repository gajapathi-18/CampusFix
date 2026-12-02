package com.campusfix.CampusFix.dto;

import com.campusfix.CampusFix.entity.ComplaintAttachment;

public class ComplaintAttachmentResponse {

    private Long id;
    private String fileName;
    private String contentType;

    public ComplaintAttachmentResponse() {
    }

    public ComplaintAttachmentResponse(ComplaintAttachment attachment) {
        this.id = attachment.getId();
        this.fileName = attachment.getFileName();
        this.contentType = attachment.getContentType();
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }
}
