package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.StatusUpdateRequest;
import com.campusfix.CampusFix.dto.StatusHistoryResponse;
import com.campusfix.CampusFix.dto.ComplaintReopenRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.StatusHistory;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.StatusHistoryRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class StatusHistoryService {

    private final ComplaintRepository complaintRepository;
    private final AssignmentRepository assignmentRepository;
    private final StatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public StatusHistoryService(
            ComplaintRepository complaintRepository,
            AssignmentRepository assignmentRepository,
            StatusHistoryRepository historyRepository,
            UserRepository userRepository,
            NotificationService notificationService) {

        this.complaintRepository = complaintRepository;
        this.assignmentRepository = assignmentRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public StatusHistoryResponse updateStatus(
            Long complaintId,
            StatusUpdateRequest request,
            String authenticatedEmail) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        ComplaintStatus oldStatus = complaint.getStatus();
        ComplaintStatus newStatus = request.getStatus();

        if (oldStatus == newStatus) {
            throw new IllegalArgumentException(
                    "Complaint already has this status");
        }

        User updatedBy = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));

        boolean isAdmin = updatedBy.getRole() == UserRole.ADMIN;
        boolean assignedToRequester = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .map(assignment -> assignment.getMaintenanceUser().getId()
                        .equals(updatedBy.getId()))
                .orElse(false);

        if (!isAdmin && !assignedToRequester) {
            throw new AccessDeniedException(
                    "Only the currently assigned maintenance staff or an Admin can update this task");
        }

        boolean validTransition =
                (oldStatus == ComplaintStatus.ASSIGNED
                        && newStatus == ComplaintStatus.IN_PROGRESS)
                || (oldStatus == ComplaintStatus.IN_PROGRESS
                        && newStatus == ComplaintStatus.RESOLVED)
                || (oldStatus == ComplaintStatus.RESOLVED
                        && newStatus == ComplaintStatus.CLOSED && isAdmin);

        if (!validTransition) {
            throw new IllegalArgumentException(
                    "Valid transitions: Assigned -> In Progress -> Resolved, or Resolved -> Closed (by Admin)");
        }

        complaint.setStatus(newStatus);
        if (newStatus == ComplaintStatus.RESOLVED
                || newStatus == ComplaintStatus.CLOSED) {
            complaint.setReopenUntil(LocalDateTime.now().plusDays(7));
        }
        complaintRepository.save(complaint);

        String remarks = request.getRemarks();
        if (remarks == null || remarks.isBlank()) {
            if (newStatus == ComplaintStatus.IN_PROGRESS) {
                remarks = "Maintenance technician started working on the complaint.";
            } else if (newStatus == ComplaintStatus.RESOLVED) {
                remarks = "Issue resolved by maintenance staff.";
            } else if (newStatus == ComplaintStatus.CLOSED) {
                remarks = "Complaint verified and closed by admin.";
            }
        }

        StatusHistory history = new StatusHistory();
        history.setComplaint(complaint);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setRemarks(remarks);
        history.setChangedBy(updatedBy);

        StatusHistory savedHistory = historyRepository.save(history);

        // Notify submitter about status updates
        if (complaint.getSubmittedBy() != null) {
            String title = "Complaint #" + complaint.getId() + " Update: " + newStatus.name();
            String message;
            if (newStatus == ComplaintStatus.IN_PROGRESS) {
                message = "Work has started on your complaint: \"" + complaint.getTitle()
                        + "\". Technician remarks: " + remarks;
            } else if (newStatus == ComplaintStatus.RESOLVED) {
                message = "Your complaint: \"" + complaint.getTitle()
                        + "\" has been marked as RESOLVED. Notes: " + remarks
                        + ". Please provide your feedback rating!";
            } else {
                message = "Your complaint: \"" + complaint.getTitle() + "\" has been closed.";
            }

            notificationService.sendNotification(
                    complaint.getSubmittedBy(),
                    title,
                    message,
                    "STATUS_UPDATE",
                    complaint.getId()
            );
        }

        // When resolved, notify admin as well
        if (newStatus == ComplaintStatus.RESOLVED) {
            notificationService.notifyAdmins(
                    "Complaint #" + complaint.getId() + " Resolved",
                    "Complaint was marked RESOLVED by " + updatedBy.getName()
                            + ". Resolution notes: " + remarks,
                    "COMPLAINT_RESOLVED",
                    complaint.getId()
            );
        }

        return new StatusHistoryResponse(savedHistory);
    }

    @Transactional
    public ComplaintResponse reopenComplaint(
            Long complaintId,
            ComplaintReopenRequest request,
            String authenticatedEmail) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Complaint not found"));
        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if (!complaint.getSubmittedBy().getId().equals(requester.getId())) {
            throw new AccessDeniedException(
                    "Only the person who submitted this complaint can reopen it");
        }
        if (complaint.getStatus() != ComplaintStatus.RESOLVED
                && complaint.getStatus() != ComplaintStatus.CLOSED) {
            throw new IllegalArgumentException(
                    "Only resolved or closed complaints can be reopened");
        }
        if (complaint.getReopenUntil() == null
                || LocalDateTime.now().isAfter(complaint.getReopenUntil())) {
            throw new IllegalArgumentException(
                    "The seven-day reopen window has expired");
        }

        Assignment latestAssignment = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .filter(assignment ->
                        assignment.getMaintenanceUser().isActive())
                .orElse(null);
        ComplaintStatus oldStatus = complaint.getStatus();
        ComplaintStatus newStatus = latestAssignment == null
                ? ComplaintStatus.SUBMITTED
                : ComplaintStatus.IN_PROGRESS;
        LocalDateTime reopenedAt = LocalDateTime.now();

        complaint.setStatus(newStatus);
        complaint.setReopenUntil(null);
        complaint.setResolutionDueAt(reopenedAt.plus(
                complaint.getPriority().getResolutionTarget()));
        complaintRepository.save(complaint);

        String reason = request.getRemarks() == null
                ? ""
                : request.getRemarks().trim();
        String remarks = reason.isEmpty()
                ? "Reopened by the submitter for further attention."
                : "Reopened by the submitter: " + reason;

        StatusHistory history = new StatusHistory();
        history.setComplaint(complaint);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setRemarks(remarks);
        history.setChangedBy(requester);
        historyRepository.save(history);

        String notificationMessage = "Complaint #"
                + complaint.getId() + " was reopened by "
                + requester.getName() + ". " + remarks;
        if (latestAssignment != null) {
            notificationService.sendNotification(
                    latestAssignment.getMaintenanceUser(),
                    "Complaint #" + complaint.getId() + " Reopened",
                    notificationMessage,
                    "COMPLAINT_REOPENED",
                    complaint.getId());
        }
        notificationService.notifyAdmins(
                "Complaint #" + complaint.getId() + " Reopened",
                notificationMessage,
                "COMPLAINT_REOPENED",
                complaint.getId());

        return new ComplaintResponse(complaint, latestAssignment);
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> getComplaintHistory(
            Long complaintId, String authenticatedEmail) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Complaint not found"));
        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        boolean isOwner = complaint.getSubmittedBy().getId()
                .equals(requester.getId());
        boolean isCurrentAssignee = requester.getRole() == UserRole.MAINTENANCE
                && assignmentRepository
                        .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                        .map(assignment -> assignment.getMaintenanceUser()
                                .getId().equals(requester.getId()))
                        .orElse(false);
        if (requester.getRole() != UserRole.ADMIN
                && !isOwner
                && !isCurrentAssignee) {
            throw new AccessDeniedException(
                    "You are not allowed to view this complaint history");
        }

        return historyRepository
                .findByComplaintIdOrderByChangedAtAsc(complaintId)
                .stream()
                .map(StatusHistoryResponse::new)
                .toList();
    }
}
