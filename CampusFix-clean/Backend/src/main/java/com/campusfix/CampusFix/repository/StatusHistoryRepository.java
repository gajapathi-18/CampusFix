package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.StatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StatusHistoryRepository
        extends JpaRepository<StatusHistory, Long> {

    List<StatusHistory> findByComplaintIdOrderByChangedAtDesc(
            Long complaintId);

    List<StatusHistory> findByComplaintIdOrderByChangedAtAsc(
            Long complaintId);
}
