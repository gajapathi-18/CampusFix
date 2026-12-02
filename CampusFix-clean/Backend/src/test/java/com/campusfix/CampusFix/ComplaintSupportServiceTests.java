package com.campusfix.CampusFix;

import com.campusfix.CampusFix.dto.SimilarComplaintResponse;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.ComplaintSupportRepository;
import com.campusfix.CampusFix.repository.UserRepository;
import com.campusfix.CampusFix.service.ComplaintSupportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplaintSupportServiceTests {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintSupportRepository supportRepository;

    @Mock
    private UserRepository userRepository;

    @Test
    void suggestsOnlyMatchingOpenReportsAndShowsSupportState() {
        User reporter = user(1L, UserRole.STUDENT);
        Complaint similar = complaint(8L, user(2L, UserRole.STUDENT));
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(complaintRepository.findPotentialDuplicateReports(
                eq("Technical"),
                eq("Building A, Room 201"),
                anyList(),
                eq(1L),
                any(Pageable.class)))
                .thenReturn(List.of(similar));
        when(supportRepository.countByComplaintId(8L)).thenReturn(3L);
        when(supportRepository.existsByComplaintIdAndUserId(8L, 1L))
                .thenReturn(true);

        ComplaintSupportService service = new ComplaintSupportService(
                complaintRepository, supportRepository, userRepository);
        List<SimilarComplaintResponse> results = service.findSimilarReports(
                " Technical ",
                " Building A, Room 201 ",
                "student@example.test");

        assertEquals(1, results.size());
        assertEquals(3L, results.get(0).getSupportCount());
        assertTrue(results.get(0).isSupportedByCurrentUser());
        verify(complaintRepository).findPotentialDuplicateReports(
                eq("Technical"),
                eq("Building A, Room 201"),
                anyList(),
                eq(1L),
                any(Pageable.class));
    }

    @Test
    void supportingTheSameOpenReportTwiceDoesNotCreateAnotherVote() {
        User reporter = user(1L, UserRole.STUDENT);
        Complaint report = complaint(8L, user(2L, UserRole.STUDENT));
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(report));
        when(supportRepository.existsByComplaintIdAndUserId(8L, 1L))
                .thenReturn(true);
        when(supportRepository.countByComplaintId(8L)).thenReturn(1L);

        ComplaintSupportService service = new ComplaintSupportService(
                complaintRepository, supportRepository, userRepository);
        SimilarComplaintResponse response = service.supportReport(
                8L, "student@example.test");

        assertEquals(1L, response.getSupportCount());
        assertTrue(response.isSupportedByCurrentUser());
        verify(supportRepository, never()).save(any());
    }

    @Test
    void reporterCannotSupportTheirOwnComplaintOrSupportResolvedReports() {
        User reporter = user(1L, UserRole.STUDENT);
        Complaint ownReport = complaint(8L, reporter);
        when(userRepository.findByEmail("student@example.test"))
                .thenReturn(Optional.of(reporter));
        when(complaintRepository.findById(8L))
                .thenReturn(Optional.of(ownReport));

        ComplaintSupportService service = new ComplaintSupportService(
                complaintRepository, supportRepository, userRepository);
        assertThrows(IllegalArgumentException.class, () ->
                service.supportReport(8L, "student@example.test"));

        ownReport.setSubmittedBy(user(2L, UserRole.STUDENT));
        ownReport.setStatus(ComplaintStatus.RESOLVED);
        assertThrows(IllegalArgumentException.class, () ->
                service.supportReport(8L, "student@example.test"));
        verify(supportRepository, never()).save(any());
    }

    @Test
    void blankLocationReturnsNoSuggestions() {
        ComplaintSupportService service = new ComplaintSupportService(
                complaintRepository, supportRepository, userRepository);

        assertTrue(service.findSimilarReports(
                "Technical", " ", "student@example.test").isEmpty());
        verify(userRepository, never()).findByEmail(any());
    }

    private User user(Long id, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setName("Campus user");
        user.setEmail("student@example.test");
        user.setRole(role);
        return user;
    }

    private Complaint complaint(Long id, User owner) {
        Complaint complaint = new Complaint();
        complaint.setId(id);
        complaint.setTitle("Projector not working");
        complaint.setCategory("Technical");
        complaint.setLocation("Building A, Room 201");
        complaint.setStatus(ComplaintStatus.SUBMITTED);
        complaint.setSubmittedBy(owner);
        return complaint;
    }
}
