package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.ComplaintSupport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplaintSupportRepository
        extends JpaRepository<ComplaintSupport, Long> {

    boolean existsByComplaintIdAndUserId(Long complaintId, Long userId);

    long countByComplaintId(Long complaintId);
}
