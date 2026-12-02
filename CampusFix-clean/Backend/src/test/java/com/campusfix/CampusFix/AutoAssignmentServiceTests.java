package com.campusfix.CampusFix;

import com.campusfix.CampusFix.dto.AutoAssignSummary;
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
import com.campusfix.CampusFix.service.AutoAssignmentService;
import com.campusfix.CampusFix.service.NotificationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AutoAssignmentServiceTests {

    private static final int CAPACITY = 2;

    @Mock
    private AssignmentRepository assignmentRepository;
    @Mock
    private ComplaintRepository complaintRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DepartmentRepository departmentRepository;
    @Mock
    private StatusHistoryRepository statusHistoryRepository;
    @Mock
    private NotificationService notificationService;

    private AutoAssignmentService service;
    private Department technical;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        service = new AutoAssignmentService(
                assignmentRepository, complaintRepository, userRepository,
                departmentRepository, statusHistoryRepository, notificationService,
                true, CAPACITY);

        technical = new Department("Technical", "Technical issues");
        technical.setId(1L);

        alice = staff(10L, "Alice");
        bob = staff(11L, "Bob");

        lenient().when(userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                1L, UserRole.MAINTENANCE)).thenReturn(List.of(alice, bob));
        lenient().when(assignmentRepository.save(any(Assignment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void assignsToTheLeastLoadedStaffMember() {
        givenLoad(row(10L, 3L), row(11L, 1L));
        Complaint complaint = complaint(1L, ComplaintPriority.MEDIUM);

        Optional<Assignment> result = service.tryAutoAssignNewComplaint(complaint);

        assertTrue(result.isPresent());
        assertEquals(11L, result.get().getMaintenanceUser().getId());
        assertNull(result.get().getAssignedBy(), "system assignments have no admin");
        assertEquals(ComplaintStatus.ASSIGNED, complaint.getStatus());

        ArgumentCaptor<StatusHistory> history = ArgumentCaptor.forClass(StatusHistory.class);
        verify(statusHistoryRepository).save(history.capture());
        assertEquals(ComplaintStatus.ASSIGNED, history.getValue().getNewStatus());
        assertNull(history.getValue().getChangedBy());

        verify(notificationService).sendNotification(
                eq(bob), any(), any(), eq("TASK_ASSIGNED"), eq(1L));
        verify(notificationService).sendNotification(
                eq(complaint.getSubmittedBy()), any(), any(), eq("STAFF_ASSIGNED"), eq(1L));
    }

    @Test
    void tieGoesToWhoeverWasAssignedLongestAgo() {
        givenLoad(row(10L, 1L), row(11L, 1L));
        when(assignmentRepository.findLastAssignedAtByDepartment(1L)).thenReturn(List.of(
                new Object[]{10L, LocalDateTime.of(2026, 1, 2, 9, 0)},
                new Object[]{11L, LocalDateTime.of(2026, 1, 1, 9, 0)}));

        Optional<Assignment> result =
                service.tryAutoAssignNewComplaint(complaint(2L, ComplaintPriority.LOW));

        assertEquals(11L, result.orElseThrow().getMaintenanceUser().getId());
    }

    @Test
    void staffWhoHaveNeverBeenAssignedComeFirstOnATie() {
        givenLoad();
        when(assignmentRepository.findLastAssignedAtByDepartment(1L)).thenReturn(List.<Object[]>of(
                new Object[]{10L, LocalDateTime.of(2026, 1, 1, 9, 0)}));

        Optional<Assignment> result =
                service.tryAutoAssignNewComplaint(complaint(3L, ComplaintPriority.MEDIUM));

        assertEquals(11L, result.orElseThrow().getMaintenanceUser().getId());
    }

    @Test
    void holdsNormalPriorityWorkWhenEveryoneIsAtCapacity() {
        givenLoad(row(10L, 2L), row(11L, 2L));
        Complaint complaint = complaint(4L, ComplaintPriority.MEDIUM);

        Optional<Assignment> result = service.tryAutoAssignNewComplaint(complaint);

        assertTrue(result.isEmpty());
        assertEquals(ComplaintStatus.SUBMITTED, complaint.getStatus());
        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void urgentWorkIgnoresCapacity() {
        givenLoad(row(10L, 2L), row(11L, 3L));

        Optional<Assignment> result =
                service.tryAutoAssignNewComplaint(complaint(5L, ComplaintPriority.URGENT));

        assertEquals(10L, result.orElseThrow().getMaintenanceUser().getId());
    }

    @Test
    void doesNothingWhenTheComplaintHasNoDepartmentOrAutoAssignIsOff() {
        Complaint unrouted = complaint(6L, ComplaintPriority.MEDIUM);
        unrouted.setDepartment(null);
        assertTrue(service.tryAutoAssignNewComplaint(unrouted).isEmpty());

        AutoAssignmentService disabled = new AutoAssignmentService(
                assignmentRepository, complaintRepository, userRepository,
                departmentRepository, statusHistoryRepository, notificationService,
                false, CAPACITY);
        assertTrue(disabled.tryAutoAssignNewComplaint(
                complaint(7L, ComplaintPriority.MEDIUM)).isEmpty());
        assertEquals(0, disabled.runScheduledSweep());

        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void returnsNothingWhenTheDepartmentHasNoActiveStaff() {
        when(userRepository.findByDepartmentIdAndRoleAndActiveTrue(1L, UserRole.MAINTENANCE))
                .thenReturn(List.of());

        assertTrue(service.tryAutoAssignNewComplaint(
                complaint(8L, ComplaintPriority.HIGH)).isEmpty());
    }

    @Test
    void adminReassignSkipsTheCurrentAssigneeAndNotifiesThem() {
        User admin = admin();
        when(userRepository.findByEmail("admin@example.test")).thenReturn(Optional.of(admin));

        Complaint complaint = complaint(9L, ComplaintPriority.MEDIUM);
        complaint.setStatus(ComplaintStatus.ASSIGNED);
        when(complaintRepository.findById(9L)).thenReturn(Optional.of(complaint));

        Assignment current = new Assignment();
        current.setComplaint(complaint);
        current.setMaintenanceUser(bob);
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(9L))
                .thenReturn(Optional.of(current));
        givenLoad(row(10L, 1L), row(11L, 0L));

        var result = service.autoAssignOne(9L, "admin@example.test");

        assertEquals(10L, result.getMaintenanceUserId(), "Bob is the current assignee");
        verify(notificationService).sendNotification(
                eq(bob), any(), any(), eq("TASK_REASSIGNED"), eq(9L));
    }

    @Test
    void adminAutoAssignRejectsUnroutedComplaints() {
        when(userRepository.findByEmail("admin@example.test"))
                .thenReturn(Optional.of(admin()));
        Complaint complaint = complaint(12L, ComplaintPriority.MEDIUM);
        complaint.setDepartment(null);
        when(complaintRepository.findById(12L)).thenReturn(Optional.of(complaint));

        assertThrows(IllegalArgumentException.class,
                () -> service.autoAssignOne(12L, "admin@example.test"));
    }

    @Test
    void nonAdminsCannotTriggerAutoAssignment() {
        User student = new User();
        student.setRole(UserRole.STUDENT);
        student.setActive(true);
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(student));

        assertThrows(IllegalArgumentException.class,
                () -> service.assignBacklogAsAdmin("student@example.test"));
    }

    @Test
    void backlogAssignsUrgentComplaintsFirstAndCountsWhatIsLeft() {
        givenLoad();
        Complaint low = complaint(20L, ComplaintPriority.LOW);
        Complaint urgent = complaint(21L, ComplaintPriority.URGENT);
        when(complaintRepository.findByStatusAndDepartmentIsNotNull(ComplaintStatus.SUBMITTED))
                .thenReturn(List.of(low, urgent));
        when(userRepository.findByEmail("admin@example.test")).thenReturn(Optional.of(admin()));

        List<Long> order = new ArrayList<>();
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(invocation -> {
            Complaint saved = invocation.getArgument(0);
            order.add(saved.getId());
            return saved;
        });

        AutoAssignSummary summary = service.assignBacklogAsAdmin("admin@example.test");

        assertEquals(List.of(21L, 20L), order);
        assertEquals(2, summary.assigned());
        assertEquals(0, summary.remaining());
    }

    // ------------------------------------------------------------------ helpers

    private void givenLoad(Object[]... rows) {
        when(assignmentRepository.countCurrentLoadByDepartment(1L)).thenReturn(Arrays.asList(rows));
    }

    private static Object[] row(Long staffId, Long count) {
        return new Object[]{staffId, count};
    }

    private User staff(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setRole(UserRole.MAINTENANCE);
        user.setActive(true);
        user.setDepartment(technical);
        return user;
    }

    private User admin() {
        User admin = new User();
        admin.setId(1L);
        admin.setName("Admin");
        admin.setRole(UserRole.ADMIN);
        admin.setActive(true);
        return admin;
    }

    private Complaint complaint(Long id, ComplaintPriority priority) {
        User reporter = new User();
        reporter.setId(99L);
        reporter.setRole(UserRole.STUDENT);

        Complaint complaint = new Complaint();
        complaint.setId(id);
        complaint.setTitle("Projector not working");
        complaint.setLocation("Lab 2");
        complaint.setPriority(priority);
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setDepartment(technical);
        complaint.setSubmittedBy(reporter);
        return complaint;
    }
}
