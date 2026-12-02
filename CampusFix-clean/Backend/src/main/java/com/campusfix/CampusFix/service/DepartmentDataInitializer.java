package com.campusfix.CampusFix.service;

import com.campusfix.CampusFix.entity.Department;
import com.campusfix.CampusFix.entity.Complaint;
import com.campusfix.CampusFix.entity.User;
import com.campusfix.CampusFix.repository.ComplaintRepository;
import com.campusfix.CampusFix.repository.DepartmentRepository;
import com.campusfix.CampusFix.repository.UserRepository;

import org.springframework.boot.CommandLineRunner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class DepartmentDataInitializer implements CommandLineRunner {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(DepartmentDataInitializer.class);

    private final DepartmentRepository departmentRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;

    public DepartmentDataInitializer(
            DepartmentRepository departmentRepository,
            ComplaintRepository complaintRepository,
            UserRepository userRepository) {
        this.departmentRepository = departmentRepository;
        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        List<Department> defaults = List.of(
                new Department("Technical",
                        "Computer, Wi-Fi, Internet, Projector and Software issues"),
                new Department("Electrical",
                        "Fan, Lights, Switches and Power issues"),
                new Department("Plumbing",
                        "Water leakage, Taps and Water supply issues"),
                new Department("Civil",
                        "Classroom infrastructure, Doors, Windows and Furniture issues"));

        defaults.forEach(department ->
                departmentRepository
                        .findByNameIgnoreCase(department.getName())
                        .orElseGet(() -> departmentRepository.save(department)));

        Department technical = departmentRepository
                .findByNameIgnoreCase("Technical")
                .orElseThrow(() ->
                        new IllegalStateException("Technical department was not created"));

        departmentRepository.findByNameIgnoreCase("IT")
                .filter(legacy -> !legacy.getId().equals(technical.getId()))
                .ifPresent(legacy -> migrateLegacyItDepartment(legacy, technical));
    }

    private void migrateLegacyItDepartment(
            Department legacy, Department technical) {
        List<Complaint> complaints =
                complaintRepository.findByDepartmentId(legacy.getId());
        complaints.forEach(complaint -> complaint.setDepartment(technical));
        complaintRepository.saveAll(complaints);

        List<User> users = userRepository.findByDepartmentId(legacy.getId());
        users.forEach(user -> user.setDepartment(technical));
        userRepository.saveAll(users);

        legacy.setActive(false);
        departmentRepository.save(legacy);
        LOGGER.info(
                "Migrated legacy IT department: {} complaints and {} users moved to Technical; IT department deactivated.",
                complaints.size(), users.size());
    }
}
