package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    List<LeaveRequest> findByRequesterId(UUID requesterId);

    List<LeaveRequest> findByRequesterIdAndStatus(UUID requesterId, LeaveStatus status);

    List<LeaveRequest> findByRequesterDepartmentIdAndStatus(UUID departmentId, LeaveStatus status);
}
