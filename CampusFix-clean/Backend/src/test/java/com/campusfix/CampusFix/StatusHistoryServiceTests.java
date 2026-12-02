package com.campusfix.CampusFix;

import com.campusfix.CampusFix.dto.ComplaintReopenRequest;
import com.campusfix.CampusFix.dto.ComplaintResponse;
import com.campusfix.CampusFix.entity.Assignment;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.ComplaintPriority;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.AssignmentRepository;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.StatusHistoryRepository;
import com.campusfix.CampusFix.repository.UserRepository;
import com.campusfix.CampusFix.service.NotificationService;
import com.campusfix.CampusFix.service.StatusHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatusHistoryServiceTests {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private StatusHistoryRepository historyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @Test
    void submitterCanReopenWithinWindowAndReceivesFreshResolutionTarget() {
        User submitter = user(1L, UserRole.STUDENT);
        User technician = user(2L, UserRole.MAINTENANCE);
        Complaint complaint = complaint(submitter);
        complaint.setStatus(ComplaintStatus.CLOSED);
        complaint.setPriority(ComplaintPriority.HIGH);
        complaint.setReopenUntil(LocalDateTime.now().plusDays(1));
        Assignment assignment = new Assignment();
        assignment.setMaintenanceUser(technician);

        when(complaintRepository.findById(8L)).thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(submitter));
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(8L))
                .thenReturn(Optional.of(assignment));
        when(complaintRepository.save(any(Complaint.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        StatusHistoryService service = service();
        ComplaintReopenRequest request = new ComplaintReopenRequest();
        request.setRemarks("The leak is still active.");
        LocalDateTime beforeReopen = LocalDateTime.now();

        ComplaintResponse response = service.reopenComplaint(
                8L, request, "student@example.test");

        assertEquals(ComplaintStatus.IN_PROGRESS, response.getStatus());
        assertNull(response.getReopenUntil());
        assertTrue(response.getTargetResolutionAt().isAfter(
                beforeReopen.plusHours(23)));
        assertTrue(response.getTargetResolutionAt().isBefore(
                beforeReopen.plusHours(25)));
        verify(historyRepository).save(any());
        verify(notificationService).sendNotification(
                eq(technician), any(), any(), eq("COMPLAINT_REOPENED"), eq(8L));
        verify(notificationService).notifyAdmins(
                any(), any(), eq("COMPLAINT_REOPENED"), eq(8L));
    }

    @Test
    void expiredReopenWindowRejectsRequestWithoutChangingComplaint() {
        User submitter = user(1L, UserRole.STUDENT);
        Complaint complaint = complaint(submitter);
        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setReopenUntil(LocalDateTime.now().minusSeconds(1));
        when(complaintRepository.findById(8L)).thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(submitter));

        assertThrows(IllegalArgumentException.class, () ->
                service().reopenComplaint(
                        8L, new ComplaintReopenRequest(),
                        "student@example.test"));
        verify(complaintRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    void unrelatedUserCannotReadComplaintTimeline() {
        User submitter = user(1L, UserRole.STUDENT);
        User unrelated = user(3L, UserRole.STUDENT);
        unrelated.setEmail("other@example.test");
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(complaint(submitter)));
        when(userRepository.findByEmail("other@example.test"))
                .thenReturn(Optional.of(unrelated));

        assertThrows(AccessDeniedException.class, () ->
                service().getComplaintHistory(8L, "other@example.test"));
        verify(historyRepository, never())
                .findByComplaintIdOrderByChangedAtAsc(8L);
    }

    private StatusHistoryService service() {
        return new StatusHistoryService(
                complaintRepository,
                assignmentRepository,
                historyRepository,
                userRepository,
                notificationService);
    }

    private User user(Long id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName("Campus user");
        user.setEmail("student@example.test");
        user.setRole(role);
        return user;
    }

    private Complaint complaint(User submitter) {
        Complaint complaint = new Complaint();
        complaint.setId(8L);
        complaint.setTitle("Water leak");
        complaint.setPriority(ComplaintPriority.MEDIUM);
        complaint.setStatus(ComplaintStatus.RESOLVED);
        complaint.setSubmittedBy(submitter);
        return complaint;
    }
}
