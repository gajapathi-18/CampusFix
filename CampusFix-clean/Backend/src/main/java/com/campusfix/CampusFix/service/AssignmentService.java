package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.AssignmentDTO;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.entity.StatusHistory;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.StatusHistoryRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;

    public AssignmentService(
            AssignmentRepository assignmentRepository,
            ComplaintRepository complaintRepository,
            UserRepository userRepository,
            StatusHistoryRepository statusHistoryRepository,
            NotificationService notificationService) {

        this.assignmentRepository = assignmentRepository;
        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public AssignmentDTO assignComplaint(
            Long complaintId,
            AssignmentDTO request,
            String assignedByEmail) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        User maintenanceUser = userRepository.findById(
                request.getMaintenanceUserId())
                .orElseThrow(() ->
                        new RuntimeException("Maintenance user not found"));

        User assignedBy = userRepository.findByEmail(
                assignedByEmail.trim().toLowerCase())
                .orElseThrow(() ->
                        new RuntimeException("Admin user not found"));

        if (!maintenanceUser.isActive()
                || maintenanceUser.getRole() != UserRole.MAINTENANCE) {
            throw new IllegalArgumentException(
                    "Selected user is not an active maintenance staff member");
        }

        if (!assignedBy.isActive()
                || assignedBy.getRole() != UserRole.ADMIN) {
            throw new IllegalArgumentException(
                    "Only an active admin can assign complaints");
        }

        if (complaint.getDepartment() == null
                || maintenanceUser.getDepartment() == null
                || !complaint.getDepartment().getId()
                        .equals(maintenanceUser.getDepartment().getId())) {
            throw new IllegalArgumentException(
                    "Maintenance staff must belong to the complaint department");
        }

        if (complaint.getStatus() == ComplaintStatus.RESOLVED
                || complaint.getStatus() == ComplaintStatus.CLOSED
                || complaint.getStatus() == ComplaintStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "This complaint cannot be assigned");
        }

        Optional<Assignment> previousAssignment =
                assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(complaintId);

        Assignment assignment = new Assignment();
        assignment.setComplaint(complaint);
        assignment.setMaintenanceUser(maintenanceUser);
        assignment.setAssignedBy(assignedBy);

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        complaintRepository.save(complaint);

        StatusHistory history = new StatusHistory();
        history.setComplaint(complaint);
        history.setOldStatus(oldStatus);
        history.setNewStatus(ComplaintStatus.ASSIGNED);
        history.setRemarks("Complaint assigned to maintenance staff " + maintenanceUser.getName() + " by Admin " + assignedBy.getName());
        history.setChangedBy(assignedBy);
        statusHistoryRepository.save(history);

        Assignment savedAssignment = assignmentRepository.save(assignment);

        // Notify newly assigned staff
        notificationService.sendNotification(
                maintenanceUser,
                "New Task Assigned: #" + complaint.getId(),
                "Assigned by Admin " + assignedBy.getName() + ": " + complaint.getTitle()
                        + " at " + complaint.getLocation()
                        + " (Priority: " + complaint.getPriority() + ")",
                "TASK_ASSIGNED",
                complaint.getId()
        );

        // If previously assigned to another staff, notify them of reassignment
        if (previousAssignment.isPresent()
                && !previousAssignment.get().getMaintenanceUser().getId().equals(maintenanceUser.getId())) {
            notificationService.sendNotification(
                    previousAssignment.get().getMaintenanceUser(),
                    "Task Reassigned: #" + complaint.getId(),
                    "Complaint #" + complaint.getId() + " has been reassigned to " + maintenanceUser.getName() + ".",
                    "TASK_REASSIGNED",
                    complaint.getId()
            );
        }

        // Notify submitter
        if (complaint.getSubmittedBy() != null) {
            notificationService.sendNotification(
                    complaint.getSubmittedBy(),
                    "Complaint #" + complaint.getId() + " Assigned",
                    "Your complaint has been assigned to " + maintenanceUser.getName()
                            + " (" + complaint.getDepartment().getName() + ").",
                    "STAFF_ASSIGNED",
                    complaint.getId()
            );
        }

        return new AssignmentDTO(savedAssignment);
    }

    @Transactional(readOnly = true)
    public List<AssignmentDTO> getComplaintAssignments(
            Long complaintId, String authenticatedEmail) {

        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        boolean isAssignedStaff = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .map(assignment -> assignment.getMaintenanceUser().getId()
                        .equals(requester.getId()))
                .orElse(false);
        if (requester.getRole() != UserRole.ADMIN && !isAssignedStaff) {
            throw new AccessDeniedException(
                    "You are not allowed to view these assignments");
        }

        return assignmentRepository
                .findByComplaintIdOrderByAssignedAtDesc(complaintId)
                .stream()
                .map(AssignmentDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssignmentDTO> getStaffAssignments(
            Long userId, String authenticatedEmail) {
        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (requester.getRole() != UserRole.ADMIN
                && !requester.getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You can only view your own assignments");
        }

        return assignmentRepository
                .findByMaintenanceUserIdOrderByAssignedAtDesc(userId)
                .stream()
                .map(AssignmentDTO::new)
                .toList();
    }
}
