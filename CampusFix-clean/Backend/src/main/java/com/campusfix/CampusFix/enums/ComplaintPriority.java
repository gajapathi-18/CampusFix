package com.campusfix.CampusFix.enums;

import java.time.Duration;

public enum ComplaintPriority {

    LOW,
    MEDIUM,
    HIGH,
    URGENT;

    public Duration getResolutionTarget() {
        return switch (this) {
            case URGENT -> Duration.ofHours(4);
            case HIGH -> Duration.ofHours(24);
            case MEDIUM -> Duration.ofDays(3);
            case LOW -> Duration.ofDays(7);
        };
    }

}
