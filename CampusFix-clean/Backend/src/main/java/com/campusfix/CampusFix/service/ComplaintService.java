package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.ComplaintRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.entity.*;
import com.campusfix.CampusFix.enums.ComplaintPriority;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.*;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
@Transactional
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintSupportRepository supportRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final AssignmentRepository assignmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;
    private final AutoAssignmentService autoAssignmentService;
    private final ComplaintAttachmentService attachmentService;

    public ComplaintService(
            ComplaintRepository complaintRepository,
            ComplaintSupportRepository supportRepository,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            AssignmentRepository assignmentRepository,
            StatusHistoryRepository statusHistoryRepository,
            NotificationService notificationService,
            AutoAssignmentService autoAssignmentService,
            ComplaintAttachmentService attachmentService) {

        this.complaintRepository = complaintRepository;
        this.supportRepository = supportRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.assignmentRepository = assignmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
        this.autoAssignmentService = autoAssignmentService;
        this.attachmentService = attachmentService;
    }

    public ComplaintResponse submitComplaint(
            ComplaintRequest request, String authenticatedEmail) {
        return submitComplaint(request, authenticatedEmail, List.of());
    }

    public ComplaintResponse submitComplaint(
            ComplaintRequest request,
            String authenticatedEmail,
            List<MultipartFile> files) {

        User user = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        if (!user.isActive()) {
            throw new RuntimeException("User account is inactive");
        }

        List<ComplaintAttachmentService.PreparedAttachment> preparedAttachments =
                files == null || files.isEmpty()
                        ? List.of()
                        : attachmentService.prepareUploads(files);

        Complaint complaint = new Complaint();
        complaint.setTitle(request.getTitle().trim());
        complaint.setDescription(request.getDescription().trim());
        complaint.setCategory(request.getCategory().trim());
        complaint.setLocation(request.getLocation().trim());
        complaint.setBuilding(trimToNull(request.getBuilding()));
        complaint.setFloor(trimToNull(request.getFloor()));
        complaint.setRoom(trimToNull(request.getRoom()));
        complaint.setPriority(
                request.getPriority() == null
                        ? ComplaintPriority.MEDIUM
                        : request.getPriority()
        );
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setSubmittedBy(user);

        // Step 3: Automatic Department Detection
        Department department = detectDepartment(
                request.getCategory(), request.getTitle(), request.getDescription());
        complaint.setDepartment(department);

        Complaint savedComplaint = complaintRepository.save(complaint);
        attachmentService.store(savedComplaint, preparedAttachments);

        // Record initial status history
        StatusHistory initialHistory = new StatusHistory();
        initialHistory.setComplaint(savedComplaint);
        initialHistory.setOldStatus(ComplaintStatus.SUBMITTED);
        initialHistory.setNewStatus(ComplaintStatus.SUBMITTED);
        initialHistory.setChangedBy(user);

        if (department == null) {
            // Case A: Complaint could not be confidently classified
            initialHistory.setRemarks("Complaint submitted. Queued for Admin department review.");
            statusHistoryRepository.save(initialHistory);

            // Notify Admin
            notificationService.notifyAdmins(
                    "Unclassified Complaint #" + savedComplaint.getId(),
                    "Complaint \"" + savedComplaint.getTitle() + "\" requires manual department classification.",
                    "UNCLASSIFIED_COMPLAINT",
                    savedComplaint.getId()
            );

            // Notify Submitter
            notificationService.sendNotification(
                    user,
                    "Complaint #" + savedComplaint.getId() + " Received",
                    "Your complaint has been submitted and is currently in review by campus administration.",
                    "COMPLAINT_RECEIVED",
                    savedComplaint.getId()
            );

        } else {
            initialHistory.setRemarks(autoAssignmentService.isEnabled()
                    ? "Routed to " + department.getName()
                            + " department. Automatic staff assignment attempted."
                    : "Routed to " + department.getName()
                            + " department. Awaiting Admin review and manual staff assignment.");
            statusHistoryRepository.save(initialHistory);

            Optional<Assignment> autoAssigned =
                    autoAssignmentService.tryAutoAssignNewComplaint(savedComplaint);

            if (autoAssigned.isEmpty()) {
                // No staff available (or auto-assignment is off): leave it for an Admin
                notificationService.notifyAdmins(
                        "Complaint #" + savedComplaint.getId() + " Awaiting Assignment",
                        "Complaint \"" + savedComplaint.getTitle() + "\" was routed to "
                                + department.getName()
                                + " and needs maintenance staff to be assigned.",
                        "COMPLAINT_ROUTED",
                        savedComplaint.getId()
                );

                notificationService.sendNotification(
                        user,
                        "Complaint #" + savedComplaint.getId() + " Routed",
                        "Your complaint was routed to the " + department.getName()
                                + " department. Maintenance staff will be assigned shortly.",
                        "COMPLAINT_ROUTED",
                        savedComplaint.getId()
                );
            }
            // When auto-assigned, the staff member and the submitter were already notified.
        }

        return toComplaintResponse(savedComplaint);
    }

    /**
     * Automatic department detection using category, title and description.
     */
    public Department detectDepartment(String category, String title, String description) {
        String combined = (
                (category != null ? category : "") + " " +
                (title != null ? title : "") + " " +
                (description != null ? description : "")
        ).toLowerCase(Locale.ROOT);

        // 1. Direct exact matches on department name
        if (category != null) {
            String cat = category.trim().toLowerCase(Locale.ROOT);
            if (cat.equals("technical") || cat.equals("it")) {
                return findActiveDepartment("Technical");
            }
            if (cat.equals("electrical")) {
                return findActiveDepartment("Electrical");
            }
            if (cat.equals("plumbing")) {
                return findActiveDepartment("Plumbing");
            }
            if (cat.equals("civil")) {
                return findActiveDepartment("Civil");
            }
        }

        // 2. Score based on domain-specific keywords
        int technicalScore = countKeywordMatches(combined, List.of(
                "computer", "pc", "laptop", "wi-fi", "wifi", "internet", "network", "lan",
                "router", "projector", "software", "hardware", "printer", "monitor",
                "screen", "display", "mouse", "keyboard", "server", "portal", "website",
                "login", "technical", "it"
        ));

        int electricalScore = countKeywordMatches(combined, List.of(
                "fan", "light", "lights", "bulb", "tube", "tubelight", "power", "electric",
                "electrical", "electricity", "switch", "switches", "socket", "wire", "wiring",
                "plug", "voltage", "breaker", "inverter", "generator", "ac", "air conditioner",
                "short circuit"
        ));

        int plumbingScore = countKeywordMatches(combined, List.of(
                "plumbing", "plumb", "water", "leak", "leakage", "tap", "taps", "faucet",
                "pipe", "pipes", "pipeline", "drain", "drainage", "sewage", "washroom",
                "toilet", "restroom", "flush", "sink", "basin", "tank", "drinking water",
                "cooler"
        ));

        int civilScore = countKeywordMatches(combined, List.of(
                "civil", "door", "doors", "window", "windows", "furniture", "desk", "desks",
                "chair", "chairs", "bench", "benches", "table", "tables", "building", "wall",
                "walls", "crack", "damage", "paint", "ceiling", "roof", "plaster", "tile",
                "tiles", "flooring", "blackboard", "whiteboard", "glass", "railing", "stairs",
                "masonry"
        ));

        int maxScore = Math.max(Math.max(technicalScore, electricalScore),
                                Math.max(plumbingScore, civilScore));

        if (maxScore == 0) {
            // Cannot confidently classify
            return null;
        }

        // Return highest scoring department
        if (maxScore == technicalScore) {
            return findActiveDepartment("Technical");
        } else if (maxScore == electricalScore) {
            return findActiveDepartment("Electrical");
        } else if (maxScore == plumbingScore) {
            return findActiveDepartment("Plumbing");
        } else {
            return findActiveDepartment("Civil");
        }
    }

    private int countKeywordMatches(String text, List<String> keywords) {
        int score = 0;
        for (String kw : keywords) {
            if (text.contains(kw)) {
                score++;
            }
        }
        return score;
    }

    private Department findActiveDepartment(String departmentName) {
        return departmentRepository.findByNameIgnoreCase(departmentName)
                .filter(Department::isActive)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getAllComplaints() {
        return complaintRepository.findAll()
                .stream()
                .map(this::toComplaintResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ComplaintResponse> getComplaintsByUser(
            Long userId, String authenticatedEmail) {

        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (requester.getRole() != UserRole.ADMIN
                && !requester.getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You can only view your own complaints");
        }

        return complaintRepository.findBySubmittedById(userId)
                .stream()
                .map(this::toComplaintResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ComplaintResponse getComplaintById(
            Long id, String authenticatedEmail) {

        Complaint complaint = complaintRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Complaint not found"));

        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("User not found"));
        boolean isOwner = complaint.getSubmittedBy().getId()
                .equals(requester.getId());
        boolean isCurrentAssignee = requester.getRole() == UserRole.MAINTENANCE
                && assignmentRepository
                        .findFirstByComplaintIdOrderByAssignedAtDesc(id)
                        .map(assignment -> assignment.getMaintenanceUser()
                                .getId().equals(requester.getId()))
                        .orElse(false);

        if (requester.getRole() != UserRole.ADMIN
                && !isOwner
                && !isCurrentAssignee) {
            throw new AccessDeniedException(
                    "You are not allowed to view this complaint");
        }

        return toComplaintResponse(complaint);
    }

    public ComplaintResponse toComplaintResponse(Complaint complaint) {
        Assignment latest = assignmentRepository
                .findFirstByComplaintIdOrderByAssignedAtDesc(complaint.getId())
                .orElse(null);
        return withSupportCount(complaint, latest);
    }

    public ComplaintResponse toComplaintResponse(Complaint complaint, Assignment assignment) {
        if (assignment == null) {
            return toComplaintResponse(complaint);
        }
        return withSupportCount(complaint, assignment);
    }

    private ComplaintResponse withSupportCount(
            Complaint complaint, Assignment assignment) {
        ComplaintResponse response = new ComplaintResponse(complaint, assignment);
        response.setSupportCount(
                supportRepository.countByComplaintId(complaint.getId()));
        return response;
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
