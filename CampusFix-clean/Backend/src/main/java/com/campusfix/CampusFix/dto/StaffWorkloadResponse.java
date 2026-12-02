package com.campusfix.CampusFix.dto;

import java.time.LocalDateTime;

public record StaffWorkloadResponse(
        Long staffId,
        String staffName,
        Long departmentId,
        String departmentName,
        long activeTasks,
        int capacity,
        LocalDateTime lastAssignedAt) {
}
