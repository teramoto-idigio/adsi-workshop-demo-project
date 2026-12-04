package com.example.attendance.leave.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveRejectRequest;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private AttendanceRecordRepository attendanceRecordRepository;

    private LeaveServiceImpl service;

    private Department department;
    private Employee employee;
    private Employee manager;
    private Department otherDepartment;
    private Employee otherManager;

    @BeforeEach
    void setUp() {
        service = new LeaveServiceImpl(
                leaveRequestRepository, employeeRepository, attendanceRecordRepository);

        department = Department.builder()
                .id(UUID.randomUUID())
                .name("Engineering")
                .build();

        employee = Employee.builder()
                .id(UUID.randomUUID())
                .name("田中太郎")
                .email("tanaka@example.com")
                .password("hashed")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(false)
                .hireDate(LocalDate.of(2024, 4, 1))
                .annualLeaveBalance(new BigDecimal("20.0"))
                .build();

        manager = Employee.builder()
                .id(UUID.randomUUID())
                .name("佐藤次郎")
                .email("sato@example.com")
                .password("hashed")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(true)
                .hireDate(LocalDate.of(2020, 4, 1))
                .build();

        otherDepartment = Department.builder()
                .id(UUID.randomUUID())
                .name("Sales")
                .build();

        otherManager = Employee.builder()
                .id(UUID.randomUUID())
                .name("鈴木三郎")
                .email("suzuki@example.com")
                .password("hashed")
                .department(otherDepartment)
                .role(Role.EMPLOYEE)
                .isManager(true)
                .hireDate(LocalDate.of(2019, 4, 1))
                .build();
    }

    @Nested
    @DisplayName("有給休暇申請作成")
    class Create {

        @Test
        @DisplayName("全日申請（単日）: daysUsed=1.0, status=PENDING")
        void create_fullDaySingle_success() {
            // Arrange
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 15),
                    LocalDate.of(2026, 7, 15),
                    LeaveType.FULL_DAY
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(request);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.PENDING);
            assertThat(result.daysUsed()).isEqualByComparingTo(new BigDecimal("1.0"));
            assertThat(result.leaveType()).isEqualTo(LeaveType.FULL_DAY);
        }

        @Test
        @DisplayName("全日申請（期間4日）: daysUsed=4.0")
        void create_fullDayRange_calculatesCorrectDays() {
            // Arrange
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 15),
                    LocalDate.of(2026, 7, 18),
                    LeaveType.FULL_DAY
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(request);

            // Assert
            assertThat(result.daysUsed()).isEqualByComparingTo(new BigDecimal("4.0"));
        }

        @Test
        @DisplayName("AM半休申請: daysUsed=0.5")
        void create_amHalf_halfDay() {
            // Arrange
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 15),
                    LocalDate.of(2026, 7, 15),
                    LeaveType.AM_HALF
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.create(request);

            // Assert
            assertThat(result.daysUsed()).isEqualByComparingTo(new BigDecimal("0.5"));
            assertThat(result.leaveType()).isEqualTo(LeaveType.AM_HALF);
        }

        @Test
        @DisplayName("残日数不足で申請不可")
        void create_insufficientBalance_throws() {
            // Arrange
            employee.setAnnualLeaveBalance(new BigDecimal("1.0"));
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 15),
                    LocalDate.of(2026, 7, 18),
                    LeaveType.FULL_DAY
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.create(request))
                    .isInstanceOf(ResponseStatusException.class)
                    .hasMessageContaining("残日数");
        }

        @Test
        @DisplayName("半休で期間指定するとエラー")
        void create_halfDayWithRange_throws() {
            // Arrange
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 15),
                    LocalDate.of(2026, 7, 16),
                    LeaveType.AM_HALF
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.create(request))
                    .isInstanceOf(ResponseStatusException.class);
        }

        @Test
        @DisplayName("終了日が開始日より前だとエラー")
        void create_endBeforeStart_throws() {
            // Arrange
            var request = new LeaveCreateRequest(
                    employee.getId(),
                    LocalDate.of(2026, 7, 18),
                    LocalDate.of(2026, 7, 15),
                    LeaveType.FULL_DAY
            );
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));

            // Act & Assert
            assertThatThrownBy(() -> service.create(request))
                    .isInstanceOf(ResponseStatusException.class);
        }
    }

    @Nested
    @DisplayName("承認")
    class Approve {

        @Test
        @DisplayName("承認: status=APPROVED, 残日数減算, AttendanceRecord生成")
        void approve_validManager_approvesAndGeneratesRecords() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 15))
                    .endDate(LocalDate.of(2026, 7, 17))
                    .leaveType(LeaveType.FULL_DAY)
                    .status(LeaveStatus.PENDING)
                    .daysUsed(new BigDecimal("3.0"))
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.approve(leaveRequest.getId(), manager.getId(), 0L);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.APPROVED);
            assertThat(employee.getAnnualLeaveBalance())
                    .isEqualByComparingTo(new BigDecimal("17.0"));

            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRecordRepository, org.mockito.Mockito.times(3)).save(captor.capture());
            assertThat(captor.getAllValues()).hasSize(3);
            assertThat(captor.getAllValues()).allMatch(r -> "PAID_LEAVE".equals(r.getWorkType()));
        }

        @Test
        @DisplayName("部門外マネージャーが承認するとエラー")
        void approve_wrongDepartmentManager_throws() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 15))
                    .endDate(LocalDate.of(2026, 7, 15))
                    .leaveType(LeaveType.FULL_DAY)
                    .status(LeaveStatus.PENDING)
                    .daysUsed(new BigDecimal("1.0"))
                    .version(0L)
                    .build();

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(otherManager.getId()))
                    .thenReturn(Optional.of(otherManager));

            // Act & Assert
            assertThatThrownBy(() -> service.approve(leaveRequest.getId(), otherManager.getId(), 0L))
                    .isInstanceOf(ResponseStatusException.class);
        }
    }

    @Nested
    @DisplayName("却下")
    class Reject {

        @Test
        @DisplayName("却下: status=REJECTED, 残日数は変わらない")
        void reject_validManager_rejectsWithoutBalanceChange() {
            // Arrange
            var leaveRequest = LeaveRequest.builder()
                    .id(UUID.randomUUID())
                    .requester(employee)
                    .startDate(LocalDate.of(2026, 7, 15))
                    .endDate(LocalDate.of(2026, 7, 15))
                    .leaveType(LeaveType.FULL_DAY)
                    .status(LeaveStatus.PENDING)
                    .daysUsed(new BigDecimal("1.0"))
                    .version(0L)
                    .build();
            var rejectRequest = new LeaveRejectRequest("繁忙期のため", 0L);

            when(leaveRequestRepository.findById(leaveRequest.getId()))
                    .thenReturn(Optional.of(leaveRequest));
            when(employeeRepository.findById(manager.getId()))
                    .thenReturn(Optional.of(manager));
            when(leaveRequestRepository.save(any(LeaveRequest.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            var result = service.reject(leaveRequest.getId(), manager.getId(), rejectRequest);

            // Assert
            assertThat(result.status()).isEqualTo(LeaveStatus.REJECTED);
            assertThat(result.rejectReason()).isEqualTo("繁忙期のため");
            assertThat(employee.getAnnualLeaveBalance())
                    .isEqualByComparingTo(new BigDecimal("20.0"));
            verify(attendanceRecordRepository, never()).save(any());
        }
    }
}
