
package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.entity.Department;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.enums.UserRole;
import com.campusfix.CampusFix.repository.DepartmentRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;

    public DepartmentService(
            DepartmentRepository departmentRepository,
            UserRepository userRepository) {
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
    }

    // Add a new department
    public Department addDepartment(String name, String description) {

        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Department name is required");
        }

        name = name.trim();

        if (departmentRepository.existsByName(name)) {
            throw new IllegalArgumentException("Department already exists");
        }

        Department department = new Department(name, description);

        return departmentRepository.save(department);
    }

    // Get all departments
    public List<Department> getAllDepartments() {
        return departmentRepository.findByActiveTrueOrderByNameAsc();
    }

    // Get department by ID
    public Department getDepartmentById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException("Department not found with ID: " + id)
                );
    }

    public List<User> getMaintenanceStaff(Long departmentId) {
        if (!departmentRepository.existsById(departmentId)) {
            throw new RuntimeException("Department not found with ID: " + departmentId);
        }

        return userRepository.findByDepartmentIdAndRoleAndActiveTrue(
                departmentId, UserRole.MAINTENANCE);
    }
}
