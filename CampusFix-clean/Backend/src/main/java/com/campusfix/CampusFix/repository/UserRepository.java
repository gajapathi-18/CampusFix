package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByDepartmentIdAndRoleAndActiveTrue(
            Long departmentId, UserRole role);

    List<User> findByDepartmentId(Long departmentId);

    boolean existsByRole(UserRole role);

    List<User> findByRoleAndActiveTrue(UserRole role);
}
