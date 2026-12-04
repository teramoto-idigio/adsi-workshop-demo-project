package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveRejectRequest;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveStatus;

import java.util.List;
import java.util.UUID;

public interface LeaveService {

    LeaveResponse create(LeaveCreateRequest request);

    List<LeaveResponse> findByRequester(UUID requesterId, LeaveStatus status);

    List<PendingLeaveResponse> findPending(UUID managerId);

    LeaveResponse approve(UUID leaveId, UUID approverId, Long version);

    LeaveResponse reject(UUID leaveId, UUID approverId, LeaveRejectRequest request);

    LeaveBalanceResponse getBalance(UUID employeeId);
}
