
package com.campusfix.CampusFix.repository;

import com.campusfix.CampusFix.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    boolean existsByName(String name);

    Optional<Department> findByNameIgnoreCase(String name);

    List<Department> findByActiveTrueOrderByNameAsc();

}
