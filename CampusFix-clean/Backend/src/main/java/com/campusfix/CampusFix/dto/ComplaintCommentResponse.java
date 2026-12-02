package com.campusfix.CampusFix.dto;

import com.campusfix.CampusFix.entity.ComplaintComment;
import java.time.LocalDateTime;

public class ComplaintCommentResponse {

    private Long id;
    private String content;
    private Long authorId;
    private String authorName;
    private String authorRole;
    private LocalDateTime createdAt;

    public ComplaintCommentResponse(ComplaintComment comment) {
        this.id = comment.getId();
        this.content = comment.getContent();
        this.authorId = comment.getAuthor().getId();
        this.authorName = comment.getAuthor().getName();
        this.authorRole = comment.getAuthor().getRole().name();
        this.createdAt = comment.getCreatedAt();
    }

    public Long getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public String getAuthorRole() {
        return authorRole;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
