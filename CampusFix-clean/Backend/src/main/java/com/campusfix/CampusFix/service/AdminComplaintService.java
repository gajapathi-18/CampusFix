package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.entity.*;
import com.campusfix.CampusFix.enums.ComplaintPriority;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class AdminComplaintService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintSupportRepository supportRepository;
    private final AssignmentRepository assignmentRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;

    public AdminComplaintService(
            ComplaintRepository complaintRepository,
            ComplaintSupportRepository supportRepository,
            AssignmentRepository assignmentRepository,
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            StatusHistoryRepository statusHistoryRepository,
            NotificationService notificationService) {

        this.complaintRepository = complaintRepository;
        this.supportRepository = supportRepository;
        this.assignmentRepository = assignmentRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getFilteredComplaints(
            ComplaintStatus status,
            ComplaintPriority priority,
            Long departmentId,
            String category) {

        return complaintRepository.findAll()
                .stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> priority == null || c.getPriority() == priority)
                .filter(c -> category == null || category.isBlank()
                        || c.getCategory().equalsIgnoreCase(category.trim()))
                .filter(c -> departmentId == null
                        || (c.getDepartment() != null
                        && c.getDepartment().getId().equals(departmentId)))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getUnassignedComplaints() {

        return complaintRepository.findAll()
                .stream()
                .filter(c -> c.getDepartment() == null
                        || assignmentRepository
                                .findFirstByComplaintIdOrderByAssignedAtDesc(c.getId())
                                .filter(assignment ->
                                        assignment.getMaintenanceUser().isActive())
                                .isEmpty())
                .filter(c -> c.getStatus() != ComplaintStatus.RESOLVED
                        && c.getStatus() != ComplaintStatus.CLOSED
                        && c.getStatus() != ComplaintStatus.REJECTED)
                .map(this::toResponse)
                .toList();
    }

    public ComplaintResponse updatePriority(
            Long complaintId,
            ComplaintPriority priority) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        if (complaint.getStatus() == ComplaintStatus.RESOLVED
                || complaint.getStatus() == ComplaintStatus.CLOSED
                || complaint.getStatus() == ComplaintStatus.REJECTED) {
            throw new IllegalArgumentException(
                    "Cannot change priority of a completed complaint");
        }

        ComplaintPriority oldPriority = complaint.getPriority();
        complaint.setPriority(priority);
        complaint.setResolutionDueAt(
                LocalDateTime.now().plus(priority.getResolutionTarget()));

        Complaint updated = complaintRepository.save(complaint);

        // Notify assigned staff member of priority change
        assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(complaintId)
                .ifPresent(assignment -> {
                    notificationService.sendNotification(
                            assignment.getMaintenanceUser(),
                            "Priority Changed: Task #" + complaint.getId(),
                            "Task priority was updated from " + oldPriority + " to " + priority + ".",
                            "PRIORITY_CHANGED",
                            complaint.getId()
                    );
                });

        return toResponse(updated);
    }

    public ComplaintResponse updateDepartment(
            Long complaintId,
            Long departmentId,
            String adminEmail) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() ->
                        new RuntimeException("Department not found"));

        User admin = userRepository.findByEmail(adminEmail.trim().toLowerCase())
                .orElseThrow(() ->
                        new RuntimeException("Admin not found"));

        complaint.setDepartment(department);

        StatusHistory history = new StatusHistory();
        history.setComplaint(complaint);
        history.setOldStatus(complaint.getStatus());
        history.setNewStatus(complaint.getStatus());
        history.setRemarks("Department routed to " + department.getName() + " by Admin " + admin.getName());
        history.setChangedBy(admin);
        statusHistoryRepository.save(history);

        Complaint saved = complaintRepository.save(complaint);

        // Notify submitter about department update
        if (complaint.getSubmittedBy() != null) {
            notificationService.sendNotification(
                    complaint.getSubmittedBy(),
                    "Complaint #" + complaint.getId() + " Routed",
                    "Your complaint was routed to the " + department.getName() + " department.",
                    "DEPARTMENT_ASSIGNED",
                    complaint.getId()
            );
        }

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintDetails(Long complaintId) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        return toResponse(complaint);
    }

    private ComplaintResponse toResponse(Complaint complaint) {
        Assignment latest = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaint.getId())
                .orElse(null);
        ComplaintResponse response = new ComplaintResponse(complaint, latest);
        response.setSupportCount(
                supportRepository.countByComplaintId(complaint.getId()));
        return response;
    }
}
