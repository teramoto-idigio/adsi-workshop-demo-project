package com.example.attendance.leave.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveRejectRequest;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
    private static final LocalTime DUMMY_CLOCK_IN = LocalTime.of(9, 0);
    private static final LocalTime DUMMY_CLOCK_OUT = LocalTime.of(18, 0);

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;

    public LeaveServiceImpl(LeaveRequestRepository leaveRequestRepository,
                            EmployeeRepository employeeRepository,
                            AttendanceRecordRepository attendanceRecordRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
    }

    @Override
    public LeaveResponse create(LeaveCreateRequest request) {
        var employee = employeeRepository.findById(request.requesterId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "社員が見つかりません"));

        validateDates(request.startDate(), request.endDate(), request.leaveType());

        var daysUsed = calculateDaysUsed(request.startDate(), request.endDate(), request.leaveType());

        if (employee.getAnnualLeaveBalance().compareTo(daysUsed) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    String.format("有給残日数が不足しています（残: %s日、申請: %s日）",
                            employee.getAnnualLeaveBalance(), daysUsed));
        }

        var leaveRequest = LeaveRequest.builder()
                .id(UuidCreator.getTimeOrderedEpoch())
                .requester(employee)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .leaveType(request.leaveType())
                .status(LeaveStatus.PENDING)
                .daysUsed(daysUsed)
                .build();

        var saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveResponse> findByRequester(UUID requesterId, LeaveStatus status) {
        List<LeaveRequest> requests;
        if (status != null) {
            requests = leaveRequestRepository.findByRequesterIdAndStatus(requesterId, status);
        } else {
            requests = leaveRequestRepository.findByRequesterId(requesterId);
        }
        return requests.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingLeaveResponse> findPending(UUID managerId) {
        var manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "社員が見つかりません"));

        if (!manager.isManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "マネージャー権限がありません");
        }

        var requests = leaveRequestRepository.findByRequesterDepartmentIdAndStatus(
                manager.getDepartment().getId(), LeaveStatus.PENDING);

        return requests.stream().map(this::toPendingResponse).toList();
    }

    @Override
    public LeaveResponse approve(UUID leaveId, UUID approverId, Long version) {
        var leaveRequest = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "申請が見つかりません"));

        var approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "承認者が見つかりません"));

        validateApprover(approver, leaveRequest);
        validateVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setApprover(approver);

        var requester = leaveRequest.getRequester();
        requester.setAnnualLeaveBalance(
                requester.getAnnualLeaveBalance().subtract(leaveRequest.getDaysUsed()));
        employeeRepository.save(requester);

        generateAttendanceRecords(leaveRequest);

        var saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    public LeaveResponse reject(UUID leaveId, UUID approverId, LeaveRejectRequest request) {
        var leaveRequest = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "申請が見つかりません"));

        var approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "承認者が見つかりません"));

        validateApprover(approver, leaveRequest);
        validateVersion(leaveRequest, request.version());

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setApprover(approver);
        leaveRequest.setRejectReason(request.reason());

        var saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public LeaveBalanceResponse getBalance(UUID employeeId) {
        var employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "社員が見つかりません"));
        return new LeaveBalanceResponse(employee.getId(), employee.getAnnualLeaveBalance());
    }

    private void validateDates(LocalDate startDate, LocalDate endDate, LeaveType leaveType) {
        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "終了日は開始日以降を指定してください");
        }
        if (leaveType != LeaveType.FULL_DAY && !startDate.equals(endDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "半休は単日のみ申請できます");
        }
    }

    private BigDecimal calculateDaysUsed(LocalDate startDate, LocalDate endDate, LeaveType leaveType) {
        if (leaveType == LeaveType.AM_HALF || leaveType == LeaveType.PM_HALF) {
            return new BigDecimal("0.5");
        }
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        return new BigDecimal(days);
    }

    private void validateApprover(Employee approver, LeaveRequest leaveRequest) {
        if (!approver.isManager()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "マネージャー権限がありません");
        }
        if (!approver.getDepartment().getId().equals(
                leaveRequest.getRequester().getDepartment().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "他部署の申請は承認できません");
        }
    }

    private void validateVersion(LeaveRequest leaveRequest, Long version) {
        if (!leaveRequest.getVersion().equals(version)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "他のユーザーにより更新されています");
        }
    }

    private void generateAttendanceRecords(LeaveRequest leaveRequest) {
        var requester = leaveRequest.getRequester();
        var startDate = leaveRequest.getStartDate();
        var endDate = leaveRequest.getEndDate();
        var workType = toWorkType(leaveRequest.getLeaveType());

        for (var date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            var clockIn = ZonedDateTime.of(date, DUMMY_CLOCK_IN, JST).toInstant();
            var clockOut = ZonedDateTime.of(date, DUMMY_CLOCK_OUT, JST).toInstant();

            var record = AttendanceRecord.builder()
                    .id(UuidCreator.getTimeOrderedEpoch())
                    .employee(requester)
                    .workDate(date)
                    .clockIn(clockIn)
                    .clockOut(clockOut)
                    .workType(workType)
                    .corrected(false)
                    .build();

            attendanceRecordRepository.save(record);
        }
    }

    private String toWorkType(LeaveType leaveType) {
        return switch (leaveType) {
            case FULL_DAY -> "PAID_LEAVE";
            case AM_HALF -> "AM_LEAVE";
            case PM_HALF -> "PM_LEAVE";
        };
    }

    private LeaveResponse toResponse(LeaveRequest request) {
        return new LeaveResponse(
                request.getId(),
                request.getRequester().getId(),
                request.getRequester().getName(),
                request.getStartDate(),
                request.getEndDate(),
                request.getLeaveType(),
                request.getDaysUsed(),
                request.getStatus(),
                request.getApprover() != null ? request.getApprover().getName() : null,
                request.getRejectReason(),
                request.getVersion(),
                request.getCreatedAt()
        );
    }

    private PendingLeaveResponse toPendingResponse(LeaveRequest request) {
        return new PendingLeaveResponse(
                request.getId(),
                request.getRequester().getId(),
                request.getRequester().getName(),
                request.getStartDate(),
                request.getEndDate(),
                request.getLeaveType(),
                request.getDaysUsed(),
                request.getVersion(),
                request.getCreatedAt()
        );
    }
}
