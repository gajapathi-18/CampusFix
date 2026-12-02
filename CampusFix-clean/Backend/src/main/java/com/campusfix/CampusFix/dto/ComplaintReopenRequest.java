package com.campusfix.CampusFix.dto;

import jakarta.validation.constraints.Size;

public class ComplaintReopenRequest {

    @Size(max = 400)
    private String remarks;

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
