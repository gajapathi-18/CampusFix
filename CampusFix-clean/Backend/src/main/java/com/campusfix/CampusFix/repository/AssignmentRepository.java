package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByComplaintIdOrderByAssignedAtDesc(Long complaintId);

    List<Assignment> findByMaintenanceUserIdOrderByAssignedAtDesc(Long userId);

    List<Assignment> findAllByOrderByAssignedAtDesc();

    boolean existsByComplaintId(Long complaintId);

    Optional<Assignment> findFirstByComplaintIdOrderByAssignedAtDesc(Long complaintId);

    @Query("SELECT COUNT(DISTINCT a.complaint.id) FROM Assignment a WHERE a.maintenanceUser.id = :staffId AND a.complaint.status IN (com.campusfix.CampusFix.enums.ComplaintStatus.ASSIGNED, com.campusfix.CampusFix.enums.ComplaintStatus.IN_PROGRESS)")
    long countActiveTasksByStaffId(@Param("staffId") Long staffId);

    @Query("SELECT a.maintenanceUser.id, COUNT(DISTINCT a.complaint.id) FROM Assignment a WHERE a.maintenanceUser.department.id = :departmentId AND a.maintenanceUser.active = true AND a.complaint.status IN (com.campusfix.CampusFix.enums.ComplaintStatus.ASSIGNED, com.campusfix.CampusFix.enums.ComplaintStatus.IN_PROGRESS) GROUP BY a.maintenanceUser.id")
    List<Object[]> countActiveTasksByDepartment(@Param("departmentId") Long departmentId);

    /**
     * Current open workload per active staff member of a department. Only the latest
     * assignment of each complaint counts, so reassigned complaints are not double counted.
     */
    @Query("SELECT a.maintenanceUser.id, COUNT(a) FROM Assignment a WHERE a.maintenanceUser.department.id = :departmentId AND a.maintenanceUser.active = true AND a.complaint.status IN (com.campusfix.CampusFix.enums.ComplaintStatus.ASSIGNED, com.campusfix.CampusFix.enums.ComplaintStatus.IN_PROGRESS) AND a.id = (SELECT MAX(a2.id) FROM Assignment a2 WHERE a2.complaint.id = a.complaint.id) GROUP BY a.maintenanceUser.id")
    List<Object[]> countCurrentLoadByDepartment(@Param("departmentId") Long departmentId);

    /** When each staff member of a department was last given a task (used as a fair tie-breaker). */
    @Query("SELECT a.maintenanceUser.id, MAX(a.assignedAt) FROM Assignment a WHERE a.maintenanceUser.department.id = :departmentId GROUP BY a.maintenanceUser.id")
    List<Object[]> findLastAssignedAtByDepartment(@Param("departmentId") Long departmentId);
}
