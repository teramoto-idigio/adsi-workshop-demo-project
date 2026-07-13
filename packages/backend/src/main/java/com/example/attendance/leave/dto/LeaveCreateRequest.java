package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record LeaveCreateRequest(
        @NotNull UUID requesterId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull LeaveType leaveType
) {
}
