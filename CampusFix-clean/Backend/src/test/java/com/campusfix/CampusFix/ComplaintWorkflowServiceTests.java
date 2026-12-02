package com.campusfix.CampusFix;

import com.campusfix.CampusFix.dto.AssignmentDTO;
import com.campusfix.CampusFix.dto.ComplaintRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.Department;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.ComplaintSupportRepository;
import com.campusfix.CampusFix.repository.DepartmentRepository;
import com.campusfix.CampusFix.repository.StatusHistoryRepository;
import com.campusfix.CampusFix.repository.UserRepository;
import com.campusfix.CampusFix.service.AssignmentService;
import com.campusfix.CampusFix.service.AutoAssignmentService;
import com.campusfix.CampusFix.service.ComplaintService;
import com.campusfix.CampusFix.service.ComplaintAttachmentService;
import com.campusfix.CampusFix.service.NotificationService;
import com.campusfix.CampusFix.service.AdminBootstrapInitializer;
import com.campusfix.CampusFix.service.AdminComplaintService;
import com.campusfix.CampusFix.service.DepartmentDataInitializer;
import com.campusfix.CampusFix.service.UserService;
import com.campusfix.CampusFix.enums.ComplaintStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentCaptor.forClass;

@ExtendWith(MockitoExtension.class)
class ComplaintWorkflowServiceTests {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintSupportRepository complaintSupportRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private StatusHistoryRepository statusHistoryRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AutoAssignmentService autoAssignmentService;

    @Mock
    private ComplaintAttachmentService attachmentService;

    @InjectMocks
    private ComplaintService complaintService;

    @InjectMocks
    private UserService userService;

    @Test
    void routesWifiComplaintButLeavesStaffAssignmentForAdmin() {
        User reporter = new User();
        reporter.setId(7L);
        reporter.setEmail("student@example.test");
        Department technical = new Department("Technical", "Technical issues");
        technical.setId(2L);
        User maintenance = new User();
        maintenance.setId(9L);
        maintenance.setRole(UserRole.MAINTENANCE);
        maintenance.setDepartment(technical);

        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(departmentRepository.findByNameIgnoreCase("Technical"))
                .thenReturn(Optional.of(technical));
        lenient().when(userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                2L, UserRole.MAINTENANCE))
                .thenReturn(List.of(maintenance));
        when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> {
                    Complaint complaint = invocation.getArgument(0);
                    complaint.setId(11L);
                    return complaint;
                });

        ComplaintRequest request = new ComplaintRequest();
        request.setTitle("Wi-Fi unavailable");
        request.setDescription("The network is down");
        request.setCategory("Wi-Fi");
        request.setLocation("Library");
        request.setBuilding("Block A");
        request.setFloor("2");
        request.setRoom("203");

        ComplaintResponse response = complaintService.submitComplaint(
                request, "student@example.test");

        assertEquals("Technical", response.getDepartmentName());
        assertEquals(2L, response.getDepartmentId());
        assertEquals(ComplaintStatus.SUBMITTED, response.getStatus());
        assertEquals("Block A", response.getBuilding());
        assertEquals("2", response.getFloor());
        assertEquals("203", response.getRoom());
        assertNull(response.getAssignedStaffId());
        verify(assignmentRepository, never()).save(any(Assignment.class));
        verify(notificationService).notifyAdmins(any(), any(), any(), any());
    }

    @Test
    void adminDepartmentRoutingDoesNotAutomaticallyAssignAvailableStaff() {
        AdminComplaintService adminComplaintService = new AdminComplaintService(
                complaintRepository,
                complaintSupportRepository,
                assignmentRepository,
                departmentRepository,
                userRepository,
                statusHistoryRepository,
                notificationService);

        Complaint complaint = new Complaint();
        complaint.setId(12L);
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        Department electrical = new Department("Electrical", "Electrical issues");
        electrical.setId(3L);
        User admin = new User();
        admin.setRole(UserRole.ADMIN);
        User maintenance = new User();
        maintenance.setRole(UserRole.MAINTENANCE);
        maintenance.setDepartment(electrical);

        when(complaintRepository.findById(12L))
                .thenReturn(Optional.of(complaint));
        when(departmentRepository.findById(3L))
                .thenReturn(Optional.of(electrical));
        when(userRepository.findByEmail("admin@example.test"))
                .thenReturn(Optional.of(admin));
        lenient().when(userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                3L, UserRole.MAINTENANCE))
                .thenReturn(List.of(maintenance));
        when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ComplaintResponse response = adminComplaintService.updateDepartment(
                12L, 3L, "admin@example.test");

        assertEquals("Electrical", response.getDepartmentName());
        assertNull(response.getAssignedStaffId());
        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void unclassifiedComplaintQueuedToAdminUnassignedQueue() {
        User reporter = new User();
        reporter.setId(7L);
        reporter.setEmail("student@example.test");
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> {
                    Complaint c = invocation.getArgument(0);
                    c.setId(10L);
                    return c;
                });

        ComplaintRequest request = new ComplaintRequest();
        request.setTitle("Strange sound");
        request.setDescription("Something is strange");
        request.setCategory("Unknown");
        request.setLocation("Library");

        ComplaintResponse response = complaintService.submitComplaint(
                request, "student@example.test");

        assertNull(response.getDepartmentName());
        assertNull(response.getDepartmentId());
        verify(notificationService).notifyAdmins(
                any(), any(), any(), any());
    }

    @Test
    void rejectsAssignmentToMaintenanceOutsideComplaintDepartment() {
        AssignmentService assignmentService = new AssignmentService(
                assignmentRepository,
                complaintRepository,
                userRepository,
                statusHistoryRepository,
                notificationService);

        Department technical = new Department("Technical", "Technical issues");
        technical.setId(1L);
        Department electrical = new Department("Electrical", "Electrical issues");
        electrical.setId(2L);

        Complaint complaint = new Complaint();
        complaint.setDepartment(technical);
        User maintenance = new User();
        maintenance.setRole(UserRole.MAINTENANCE);
        maintenance.setDepartment(electrical);
        User admin = new User();
        admin.setRole(UserRole.ADMIN);

        when(complaintRepository.findById(3L))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findById(4L)).thenReturn(Optional.of(maintenance));
        when(userRepository.findByEmail("admin@example.test"))
                .thenReturn(Optional.of(admin));

        AssignmentDTO request = new AssignmentDTO();
        request.setMaintenanceUserId(4L);

        assertThrows(IllegalArgumentException.class, () ->
                assignmentService.assignComplaint(
                        3L, request, "admin@example.test"));
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    void publicRegistrationCannotCreateAdminOrMaintenanceAccounts() {
        User user = new User();
        user.setRole(UserRole.ADMIN);

        assertThrows(IllegalArgumentException.class, () ->
                userService.registerUser(user, null));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registrationRejectsPasswordsBelowTheMinimumLength() {
        User user = new User();
        user.setName("Campus Student");
        user.setEmail("student@example.test");
        user.setPassword("short-pass");
        user.setRole(UserRole.STUDENT);

        assertThrows(IllegalArgumentException.class, () ->
                userService.registerUser(user, null));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void bootstrapCreatesHashedAdminOnlyWhenNoAdminExists() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);
        when(passwordEncoder.encode("a-long-bootstrap-password"))
                .thenReturn("bcrypt-hash");

        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
                userRepository,
                passwordEncoder,
                true,
                "Bootstrap Admin",
                "Admin@Example.Test",
                "a-long-bootstrap-password");

        initializer.run();

        org.mockito.ArgumentCaptor<User> userCaptor = forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User createdAdmin = userCaptor.getValue();
        assertEquals(UserRole.ADMIN, createdAdmin.getRole());
        assertEquals("admin@example.test", createdAdmin.getEmail());
        assertEquals("bcrypt-hash", createdAdmin.getPassword());
    }

    @Test
    void bootstrapDoesNotCreateAdminWhenDisabled() {
        when(userRepository.existsByRole(UserRole.ADMIN)).thenReturn(false);

        AdminBootstrapInitializer initializer = new AdminBootstrapInitializer(
                userRepository,
                passwordEncoder,
                false,
                "Bootstrap Admin",
                "",
                "");

        initializer.run();

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void migratesLegacyItComplaintsAndUsersWithoutDeletingTheDepartment() {
        Department technical = new Department("Technical", "Technical issues");
        technical.setId(2L);
        Department electrical = new Department("Electrical", "Electrical issues");
        electrical.setId(3L);
        Department plumbing = new Department("Plumbing", "Plumbing issues");
        plumbing.setId(4L);
        Department civil = new Department("Civil", "Civil issues");
        civil.setId(5L);
        Department legacyIt = new Department("IT", "Legacy department");
        legacyIt.setId(1L);
        when(departmentRepository.findByNameIgnoreCase(any()))
                .thenAnswer(invocation -> {
                    String name = invocation.getArgument(0);
                    return switch (name) {
                        case "Technical" -> Optional.of(technical);
                        case "Electrical" -> Optional.of(electrical);
                        case "Plumbing" -> Optional.of(plumbing);
                        case "Civil" -> Optional.of(civil);
                        case "IT" -> Optional.of(legacyIt);
                        default -> Optional.empty();
                    };
                });

        Complaint legacyComplaint = new Complaint();
        legacyComplaint.setDepartment(legacyIt);
        User legacyStaff = new User();
        legacyStaff.setDepartment(legacyIt);
        when(complaintRepository.findByDepartmentId(1L))
                .thenReturn(List.of(legacyComplaint));
        when(userRepository.findByDepartmentId(1L))
                .thenReturn(List.of(legacyStaff));

        new DepartmentDataInitializer(
                departmentRepository, complaintRepository, userRepository).run();

        assertEquals(technical, legacyComplaint.getDepartment());
        assertEquals(technical, legacyStaff.getDepartment());
        org.junit.jupiter.api.Assertions.assertFalse(legacyIt.isActive());
        verify(departmentRepository).save(legacyIt);
    }

    @Test
    void autoAssignedComplaintSkipsTheManualAssignmentNotice() {
        User reporter = new User();
        reporter.setId(7L);
        reporter.setEmail("student@example.test");
        Department technical = new Department("Technical", "Technical issues");
        technical.setId(2L);

        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(departmentRepository.findByNameIgnoreCase("Technical"))
                .thenReturn(Optional.of(technical));
        when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> {
                    Complaint complaint = invocation.getArgument(0);
                    complaint.setId(15L);
                    return complaint;
                });
        when(autoAssignmentService.tryAutoAssignNewComplaint(any(Complaint.class)))
                .thenReturn(Optional.of(new Assignment()));

        ComplaintRequest request = new ComplaintRequest();
        request.setTitle("Wi-Fi unavailable");
        request.setDescription("The network is down");
        request.setCategory("Wi-Fi");
        request.setLocation("Library");

        complaintService.submitComplaint(request, "student@example.test");

        verify(autoAssignmentService).tryAutoAssignNewComplaint(any(Complaint.class));
        verify(notificationService, never()).notifyAdmins(any(), any(), any(), any());
    }
}
