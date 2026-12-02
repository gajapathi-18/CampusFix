package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.ComplaintCommentRequest;
import com.campusfix.CampusFix.dto.ComplaintCommentResponse;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.ComplaintComment;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.ComplaintCommentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class ComplaintDiscussionService {

    private static final int MAX_COMMENT_LENGTH = 2000;

    private final ComplaintRepository complaintRepository;
    private final ComplaintCommentRepository commentRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ComplaintDiscussionService(
            ComplaintRepository complaintRepository,
            ComplaintCommentRepository commentRepository,
            AssignmentRepository assignmentRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.complaintRepository = complaintRepository;
        this.commentRepository = commentRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<ComplaintCommentResponse> getComments(
            Long complaintId, String authenticatedEmail) {
        getAuthorizedContext(complaintId, authenticatedEmail);
        return commentRepository
                .findByComplaintIdOrderByCreatedAtAscIdAsc(complaintId)
                .stream()
                .map(ComplaintCommentResponse::new)
                .toList();
    }

    public ComplaintCommentResponse addComment(
            Long complaintId,
            ComplaintCommentRequest request,
            String authenticatedEmail) {
        DiscussionContext context = getAuthorizedContext(
                complaintId, authenticatedEmail);

        String content = request == null || request.getContent() == null
                ? ""
                : request.getContent().trim();
        if (content.isEmpty() || content.length() > MAX_COMMENT_LENGTH) {
            throw new IllegalArgumentException(
                    "Comment must contain 1 to 2000 characters");
        }

        ComplaintComment comment = new ComplaintComment();
        comment.setComplaint(context.complaint());
        comment.setAuthor(context.requester());
        comment.setContent(content);

        ComplaintComment savedComment = commentRepository.save(comment);
        notifyParticipants(context, savedComment);
        return new ComplaintCommentResponse(savedComment);
    }

    private DiscussionContext getAuthorizedContext(
            Long complaintId, String authenticatedEmail) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));
        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!requester.isActive()) {
            throw new AccessDeniedException(
                    "Inactive users cannot access complaint discussions");
        }

        Assignment latestAssignment = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .orElse(null);
        boolean isOwner = complaint.getSubmittedBy().getId()
                .equals(requester.getId());
        boolean isCurrentAssignee = latestAssignment != null
                && latestAssignment.getMaintenanceUser().getId()
                        .equals(requester.getId())
                && requester.getRole() == UserRole.MAINTENANCE;

        if (requester.getRole() != UserRole.ADMIN
                && !isOwner
                && !isCurrentAssignee) {
            throw new AccessDeniedException(
                    "You are not allowed to access this complaint discussion");
        }

        return new DiscussionContext(
                complaint, requester, latestAssignment);
    }

    private void notifyParticipants(
            DiscussionContext context, ComplaintComment comment) {
        Set<Long> notifiedUserIds = new HashSet<>();
        List<User> recipients = new ArrayList<>();
        User author = context.requester();
        User submitter = context.complaint().getSubmittedBy();
        User assignee = context.latestAssignment() == null
                ? null
                : context.latestAssignment().getMaintenanceUser();

        addRecipient(recipients, notifiedUserIds, submitter, author);
        addRecipient(recipients, notifiedUserIds, assignee, author);

        if (assignee == null
                && author.getRole() != UserRole.ADMIN
                && author.getRole() != UserRole.MAINTENANCE) {
            for (User admin : userRepository.findByRoleAndActiveTrue(
                    UserRole.ADMIN)) {
                addRecipient(recipients, notifiedUserIds, admin, author);
            }
        }

        for (User recipient : recipients) {
            notificationService.sendNotification(
                    recipient,
                    "New discussion reply on complaint #" + context.complaint().getId(),
                    author.getName() + " replied to \"" + context.complaint().getTitle() + "\".",
                    "COMPLAINT_COMMENT",
                    context.complaint().getId());
        }
    }

    private void addRecipient(
            List<User> recipients,
            Set<Long> notifiedUserIds,
            User candidate,
            User author) {
        if (candidate != null
                && candidate.isActive()
                && !candidate.getId().equals(author.getId())
                && notifiedUserIds.add(candidate.getId())) {
            recipients.add(candidate);
        }
    }

    private record DiscussionContext(
            Complaint complaint, User requester, Assignment latestAssignment) {
    }
}
