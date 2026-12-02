package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.ComplaintComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintCommentRepository
        extends JpaRepository<ComplaintComment, Long> {

    List<ComplaintComment> findByComplaintIdOrderByCreatedAtAscIdAsc(
            Long complaintId);
}
