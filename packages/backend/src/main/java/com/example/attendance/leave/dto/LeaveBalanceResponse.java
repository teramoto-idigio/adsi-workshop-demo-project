package com.example.attendance.leave.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record LeaveBalanceResponse(
        UUID employeeId,
        BigDecimal annualLeaveBalance
) {
}
