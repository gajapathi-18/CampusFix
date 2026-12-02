package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.ComplaintAttachment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplaintAttachmentRepository
        extends JpaRepository<ComplaintAttachment, Long> {

    List<ComplaintAttachment> findByComplaintIdOrderById(Long complaintId);

    Optional<ComplaintAttachment> findByIdAndComplaintId(
            Long id, Long complaintId);
}
