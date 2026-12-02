package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.dto.SimilarComplaintResponse;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.ComplaintSupport;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.ComplaintStatus;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.ComplaintSupportRepository;
import com.campusfix.CampusFix.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class ComplaintSupportService {

    private static final List<ComplaintStatus> ACTIVE_STATUSES = List.of(
            ComplaintStatus.SUBMITTED,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS);

    private final ComplaintRepository complaintRepository;
    private final ComplaintSupportRepository supportRepository;
    private final UserRepository userRepository;

    public ComplaintSupportService(
            ComplaintRepository complaintRepository,
            ComplaintSupportRepository supportRepository,
            UserRepository userRepository) {
        this.complaintRepository = complaintRepository;
        this.supportRepository = supportRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<SimilarComplaintResponse> findSimilarReports(
            String category, String location, String authenticatedEmail) {
        if (category == null || category.isBlank()
                || location == null || location.isBlank()) {
            return List.of();
        }

        User requester = findReporter(authenticatedEmail);
        return complaintRepository.findPotentialDuplicateReports(
                        category.trim(),
                        location.trim(),
                        ACTIVE_STATUSES,
                        requester.getId(),
                        PageRequest.of(0, 5))
                .stream()
                .map(complaint -> toResponse(complaint, requester))
                .toList();
    }

    public SimilarComplaintResponse supportReport(
            Long complaintId, String authenticatedEmail) {
        User requester = findReporter(authenticatedEmail);
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Complaint not found"));

        if (complaint.getSubmittedBy().getId().equals(requester.getId())) {
            throw new IllegalArgumentException(
                    "You cannot support your own complaint");
        }
        if (!ACTIVE_STATUSES.contains(complaint.getStatus())) {
            throw new IllegalArgumentException(
                    "Only active complaints can receive support");
        }

        if (!supportRepository.existsByComplaintIdAndUserId(
                complaintId, requester.getId())) {
            supportRepository.save(new ComplaintSupport(complaint, requester));
        }

        return toResponse(complaint, requester);
    }

    private User findReporter(String authenticatedEmail) {
        User requester = userRepository.findByEmail(
                        authenticatedEmail.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if (requester.getRole() != UserRole.STUDENT
                && requester.getRole() != UserRole.STAFF) {
            throw new IllegalArgumentException(
                    "Only students and staff can use report support");
        }
        if (!requester.isActive()) {
            throw new IllegalArgumentException("User account is inactive");
        }
        return requester;
    }

    private SimilarComplaintResponse toResponse(
            Complaint complaint, User requester) {
        return new SimilarComplaintResponse(
                complaint,
                supportRepository.countByComplaintId(complaint.getId()),
                supportRepository.existsByComplaintIdAndUserId(
                        complaint.getId(), requester.getId()));
    }
}
