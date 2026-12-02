package com.campusfix.CampusFix;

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
import com.campusfix.CampusFix.service.ComplaintDiscussionService;
import com.campusfix.CampusFix.service.NotificationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplaintDiscussionServiceTests {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintCommentRepository commentRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private ComplaintDiscussionService discussionService;

    @Test
    void ownerCanPostAndAssignedStaffIsNotified() {
        User owner = user(1L, "student@example.test", UserRole.STUDENT);
        User maintenance = user(2L, "worker@example.test", UserRole.MAINTENANCE);
        Complaint complaint = complaint(owner);
        Assignment assignment = new Assignment();
        assignment.setMaintenanceUser(maintenance);
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(owner));
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(8L))
                .thenReturn(Optional.of(assignment));
        when(commentRepository.save(any(ComplaintComment.class)))
                .thenAnswer(invocation -> {
                    ComplaintComment comment = invocation.getArgument(0);
                    comment.setId(12L);
                    return comment;
                });

        ComplaintCommentRequest request = new ComplaintCommentRequest();
        request.setContent("  I can provide access after 2 PM.  ");

        ComplaintCommentResponse response = discussionService.addComment(
                8L, request, "student@example.test");

        assertEquals(12L, response.getId());
        assertEquals("I can provide access after 2 PM.", response.getContent());
        assertEquals("Student", response.getAuthorName());
        verify(notificationService).sendNotification(
                org.mockito.ArgumentMatchers.eq(maintenance),
                any(), any(), any(), org.mockito.ArgumentMatchers.eq(8L));
    }

    @Test
    void currentAssigneeCanReplyAndNotifiesTheSubmitter() {
        User owner = user(1L, "student@example.test", UserRole.STUDENT);
        User maintenance = user(2L, "worker@example.test", UserRole.MAINTENANCE);
        Complaint complaint = complaint(owner);
        Assignment assignment = new Assignment();
        assignment.setMaintenanceUser(maintenance);
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(complaint));
        when(userRepository.findByEmail("worker@example.test"))
                .thenReturn(Optional.of(maintenance));
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(8L))
                .thenReturn(Optional.of(assignment));
        when(commentRepository.save(any(ComplaintComment.class)))
                .thenAnswer(invocation -> {
                    ComplaintComment comment = invocation.getArgument(0);
                    comment.setId(13L);
                    return comment;
                });

        ComplaintCommentRequest request = new ComplaintCommentRequest();
        request.setContent("I will inspect it this afternoon.");

        ComplaintCommentResponse response = discussionService.addComment(
                8L, request, "worker@example.test");

        assertEquals(13L, response.getId());
        assertEquals("Maintenance", response.getAuthorName());
        verify(notificationService).sendNotification(
                org.mockito.ArgumentMatchers.eq(owner),
                any(), any(), any(), org.mockito.ArgumentMatchers.eq(8L));
    }

    @Test
    void unrelatedUserCannotReadOrPostInDiscussion() {
        User owner = user(1L, "owner@example.test", UserRole.STUDENT);
        User unrelated = user(3L, "other@example.test", UserRole.STUDENT);
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(complaint(owner)));
        when(userRepository.findByEmail("other@example.test"))
                .thenReturn(Optional.of(unrelated));
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(8L))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                discussionService.getComments(8L, "other@example.test"));

        ComplaintCommentRequest request = new ComplaintCommentRequest();
        request.setContent("Unauthorized message");
        assertThrows(AccessDeniedException.class, () ->
                discussionService.addComment(
                        8L, request, "other@example.test"));

        verify(commentRepository, never())
                .findByComplaintIdOrderByCreatedAtAscIdAsc(8L);
        verify(commentRepository, never()).save(any(ComplaintComment.class));
    }

    @Test
    void rejectsBlankMessages() {
        User owner = user(1L, "owner@example.test", UserRole.STUDENT);
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(complaint(owner)));
        when(userRepository.findByEmail("owner@example.test"))
                .thenReturn(Optional.of(owner));
        when(assignmentRepository.findFirstByComplaintIdOrderByAssignedAtDesc(8L))
                .thenReturn(Optional.empty());

        ComplaintCommentRequest request = new ComplaintCommentRequest();
        request.setContent("    ");

        assertThrows(IllegalArgumentException.class, () ->
                discussionService.addComment(
                        8L, request, "owner@example.test"));
        verify(commentRepository, never()).save(any(ComplaintComment.class));
    }

    private User user(Long id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName(role == UserRole.STUDENT ? "Student" : "Maintenance");
        user.setEmail(email);
        user.setRole(role);
        user.setActive(true);
        return user;
    }

    private Complaint complaint(User owner) {
        Complaint complaint = new Complaint();
        complaint.setId(8L);
        complaint.setTitle("Broken projector");
        complaint.setSubmittedBy(owner);
        return complaint;
    }
}
