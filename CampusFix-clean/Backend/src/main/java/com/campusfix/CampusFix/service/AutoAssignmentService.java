package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.AssignmentDTO;
import com.campusfix.CampusFix.dto.AutoAssignSettings;
import com.campusfix.CampusFix.dto.AutoAssignSummary;
import com.campusfix.CampusFix.dto.StaffWorkloadResponse;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.Department;
import com.campusfix.CampusFix.entity.StatusHistory;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.ComplaintPriority;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.DepartmentRepository;
import com.campusfix.CampusFix.repository.StatusHistoryRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Assigns routed complaints to the least-loaded active maintenance staff member of the
 * complaint's department.
 *
 * Selection rules:
 * 1. Only active MAINTENANCE users of the complaint's department are candidates.
 * 2. Staff with the fewest open (ASSIGNED / IN_PROGRESS) tasks win.
 * 3. Ties go to whoever was given a task longest ago, so work rotates fairly.
 * 4. Staff at the configured capacity are skipped, except for HIGH and URGENT complaints,
 *    which are always assigned to the least-loaded person.
 */
@Service
@Transactional
public class AutoAssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;
    private final boolean enabled;
    private final int maxActiveTasks;

    public AutoAssignmentService(
            AssignmentRepository assignmentRepository,
            ComplaintRepository complaintRepository,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            StatusHistoryRepository statusHistoryRepository,
            NotificationService notificationService,
            @Value("${campusfix.auto-assign.enabled:true}") boolean enabled,
            @Value("${campusfix.auto-assign.max-active-tasks:10}") int maxActiveTasks) {

        this.assignmentRepository = assignmentRepository;
        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.notificationService = notificationService;
        this.enabled = enabled;
        this.maxActiveTasks = Math.max(1, maxActiveTasks);
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Transactional(readOnly = true)
    public AutoAssignSettings getSettings() {
        return new AutoAssignSettings(enabled, maxActiveTasks);
    }

    /** Called when a complaint is submitted. Does nothing when auto-assignment is switched off. */
    public Optional<Assignment> tryAutoAssignNewComplaint(Complaint complaint) {
        if (!enabled || complaint.getStatus() != ComplaintStatus.SUBMITTED) {
            return Optional.empty();
        }
        return autoAssign(complaint, null);
    }

    /** Admin action: assign (or reassign) one complaint to the least-loaded eligible staff member. */
    public AssignmentDTO autoAssignOne(Long complaintId, String adminEmail) {
        User admin = requireActiveAdmin(adminEmail);

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new RuntimeException("Complaint not found"));

        if (complaint.getDepartment() == null) {
            throw new IllegalArgumentException(
                    "Route the complaint to a department before auto-assigning it");
        }
        if (complaint.getStatus() != ComplaintStatus.SUBMITTED
                && complaint.getStatus() != ComplaintStatus.ASSIGNED) {
            throw new IllegalArgumentException(
                    "Only submitted or assigned complaints can be auto-assigned");
        }

        Assignment assignment = autoAssign(complaint, admin)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No available maintenance staff in "
                                + complaint.getDepartment().getName()));
        return new AssignmentDTO(assignment);
    }

    /** Admin action: assign every routed, unassigned complaint (highest priority first). */
    public AutoAssignSummary assignBacklogAsAdmin(String adminEmail) {
        return assignBacklog(requireActiveAdmin(adminEmail));
    }

    /** Scheduled sweep: picks up complaints that could not be assigned earlier. */
    public int runScheduledSweep() {
        if (!enabled) {
            return 0;
        }
        return assignBacklog(null).assigned();
    }

    private AutoAssignSummary assignBacklog(User actor) {
        List<Complaint> pending = new ArrayList<>(
                complaintRepository.findByStatusAndDepartmentIsNotNull(ComplaintStatus.SUBMITTED));

        pending.sort(Comparator
                .comparingInt((Complaint c) -> -c.getPriority().ordinal())
                .thenComparing(Complaint::getCreatedAt,
                        Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())));

        int assigned = 0;
        for (Complaint complaint : pending) {
            if (autoAssign(complaint, actor).isPresent()) {
                assigned++;
            }
        }
        return new AutoAssignSummary(assigned, pending.size() - assigned);
    }

    @Transactional(readOnly = true)
    public List<StaffWorkloadResponse> getStaffWorkload() {
        List<StaffWorkloadResponse> result = new ArrayList<>();

        for (Department department : departmentRepository.findByActiveTrueOrderByNameAsc()) {
            Map<Long, Long> load = currentLoad(department.getId());
            Map<Long, LocalDateTime> lastAssigned = lastAssignedAt(department.getId());

            for (User staff : userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                    department.getId(), UserRole.MAINTENANCE)) {
                result.add(new StaffWorkloadResponse(
                        staff.getId(),
                        staff.getName(),
                        department.getId(),
                        department.getName(),
                        load.getOrDefault(staff.getId(), 0L),
                        maxActiveTasks,
                        lastAssigned.get(staff.getId())));
            }
        }

        result.sort(Comparator
                .comparing(StaffWorkloadResponse::departmentName)
                .thenComparingLong(StaffWorkloadResponse::activeTasks));
        return result;
    }

    // ------------------------------------------------------------------ internals

    private Optional<Assignment> autoAssign(Complaint complaint, User actor) {
        if (complaint.getDepartment() == null) {
            return Optional.empty();
        }

        Optional<Assignment> previous = complaint.getStatus() == ComplaintStatus.ASSIGNED
                ? assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(complaint.getId())
                : Optional.empty();
        Long previousStaffId = previous
                .map(a -> a.getMaintenanceUser().getId())
                .orElse(null);

        Optional<Candidate> pick = pickStaff(complaint, previousStaffId);
        if (pick.isEmpty()) {
            return Optional.empty();
        }

        User staff = pick.get().staff();
        long load = pick.get().activeTasks();
        Department department = complaint.getDepartment();

        Assignment assignment = new Assignment();
        assignment.setComplaint(complaint);
        assignment.setMaintenanceUser(staff);
        assignment.setAssignedBy(actor);

        ComplaintStatus oldStatus = complaint.getStatus();
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        complaintRepository.save(complaint);

        StatusHistory history = new StatusHistory();
        history.setComplaint(complaint);
        history.setOldStatus(oldStatus);
        history.setNewStatus(ComplaintStatus.ASSIGNED);
        history.setChangedBy(actor);
        history.setRemarks("Auto-assigned to " + staff.getName()
                + " (" + department.getName() + ", " + load + " open task(s) before this one)"
                + (actor != null ? ", triggered by Admin " + actor.getName() : "")
                + ".");
        statusHistoryRepository.save(history);

        Assignment saved = assignmentRepository.save(assignment);

        notificationService.sendNotification(
                staff,
                "New Task Assigned: #" + complaint.getId(),
                "Auto-assigned: " + complaint.getTitle()
                        + " at " + complaint.getLocation()
                        + " (Priority: " + complaint.getPriority() + ")",
                "TASK_ASSIGNED",
                complaint.getId());

        if (previousStaffId != null && !previousStaffId.equals(staff.getId())) {
            notificationService.sendNotification(
                    previous.get().getMaintenanceUser(),
                    "Task Reassigned: #" + complaint.getId(),
                    "Complaint #" + complaint.getId() + " has been reassigned to "
                            + staff.getName() + ".",
                    "TASK_REASSIGNED",
                    complaint.getId());
        }

        if (complaint.getSubmittedBy() != null) {
            notificationService.sendNotification(
                    complaint.getSubmittedBy(),
                    "Complaint #" + complaint.getId() + " Assigned",
                    "Your complaint has been assigned to " + staff.getName()
                            + " (" + department.getName() + ").",
                    "STAFF_ASSIGNED",
                    complaint.getId());
        }

        return Optional.of(saved == null ? assignment : saved);
    }

    private Optional<Candidate> pickStaff(Complaint complaint, Long excludedStaffId) {
        Long departmentId = complaint.getDepartment().getId();

        List<User> staff = userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                departmentId, UserRole.MAINTENANCE);
        if (staff.isEmpty()) {
            return Optional.empty();
        }

        Map<Long, Long> load = currentLoad(departmentId);
        Map<Long, LocalDateTime> lastAssigned = lastAssignedAt(departmentId);
        boolean ignoreCapacity = complaint.getPriority() == ComplaintPriority.HIGH
                || complaint.getPriority() == ComplaintPriority.URGENT;

        return staff.stream()
                .filter(user -> excludedStaffId == null || !excludedStaffId.equals(user.getId()))
                .filter(user -> ignoreCapacity
                        || load.getOrDefault(user.getId(), 0L) < maxActiveTasks)
                .min(Comparator
                        .comparingLong((User user) -> load.getOrDefault(user.getId(), 0L))
                        .thenComparing(user -> lastAssigned.getOrDefault(
                                user.getId(), LocalDateTime.MIN))
                        .thenComparing(User::getId))
                .map(user -> new Candidate(user, load.getOrDefault(user.getId(), 0L)));
    }

    private Map<Long, Long> currentLoad(Long departmentId) {
        Map<Long, Long> load = new HashMap<>();
        for (Object[] row : assignmentRepository.countCurrentLoadByDepartment(departmentId)) {
            load.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return load;
    }

    private Map<Long, LocalDateTime> lastAssignedAt(Long departmentId) {
        Map<Long, LocalDateTime> last = new HashMap<>();
        for (Object[] row : assignmentRepository.findLastAssignedAtByDepartment(departmentId)) {
            if (row[1] instanceof LocalDateTime time) {
                last.put(((Number) row[0]).longValue(), time);
            }
        }
        return last;
    }

    private User requireActiveAdmin(String email) {
        User admin = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        if (!admin.isActive() || admin.getRole() != UserRole.ADMIN) {
            throw new IllegalArgumentException("Only an active admin can trigger auto-assignment");
        }
        return admin;
    }

    private record Candidate(User staff, long activeTasks) {
    }
}
