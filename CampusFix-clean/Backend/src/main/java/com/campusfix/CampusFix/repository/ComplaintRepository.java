package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.enums.ComplaintStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    // Find complaints submitted by a particular user
    List<Complaint> findBySubmittedById(Long userId);

    // Find complaints by status
    List<Complaint> findByStatus(ComplaintStatus status);

    // Find complaints assigned to a department
    List<Complaint> findByDepartmentId(Long departmentId);

    // Routed complaints with the given status (used by the auto-assignment backlog sweep)
    List<Complaint> findByStatusAndDepartmentIsNotNull(ComplaintStatus status);

    // Count complaints by status
    long countByStatus(ComplaintStatus status);

    @Query("""
            SELECT complaint
            FROM Complaint complaint
            WHERE LOWER(TRIM(complaint.category)) = LOWER(TRIM(:category))
              AND LOWER(TRIM(complaint.location)) = LOWER(TRIM(:location))
              AND complaint.status IN :statuses
              AND complaint.submittedBy.id <> :submittedById
            ORDER BY complaint.createdAt DESC
            """)
    List<Complaint> findPotentialDuplicateReports(
            @Param("category") String category,
            @Param("location") String location,
            @Param("statuses") List<ComplaintStatus> statuses,
            @Param("submittedById") Long submittedById,
            Pageable pageable);
}
