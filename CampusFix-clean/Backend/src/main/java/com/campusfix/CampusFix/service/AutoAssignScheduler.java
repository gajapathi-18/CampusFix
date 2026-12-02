package com.campusfix.CampusFix.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically assigns complaints that were routed but could not be assigned at submission
 * time, for example because every staff member was at capacity or staff were added later.
 */
@Component
public class AutoAssignScheduler {

    private static final Logger log = LoggerFactory.getLogger(AutoAssignScheduler.class);

    private final AutoAssignmentService autoAssignmentService;

    public AutoAssignScheduler(AutoAssignmentService autoAssignmentService) {
        this.autoAssignmentService = autoAssignmentService;
    }

    @Scheduled(
            initialDelayString = "${campusfix.auto-assign.sweep-interval-ms:300000}",
            fixedDelayString = "${campusfix.auto-assign.sweep-interval-ms:300000}")
    public void sweepUnassignedComplaints() {
        try {
            int assigned = autoAssignmentService.runScheduledSweep();
            if (assigned > 0) {
                log.info("Auto-assignment sweep assigned {} complaint(s)", assigned);
            }
        } catch (RuntimeException exception) {
            log.warn("Auto-assignment sweep failed", exception);
        }
    }
}
