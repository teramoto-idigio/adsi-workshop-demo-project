package com.example.attendance.leave.repository;

import com.example.attendance.common.config.JpaAuditingConfig;
import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(JpaAuditingConfig.class)
@ActiveProfiles("test")
class LeaveRequestRepositoryTest {

    @Autowired
    private LeaveRequestRepository repository;

    @Autowired
    private EntityManager em;

    private Employee employee;
    private Department department;

    @BeforeEach
    void setUp() {
        department = Department.builder()
                .id(UUID.randomUUID())
                .name("Engineering")
                .build();
        em.persist(department);

        employee = Employee.builder()
                .id(UUID.randomUUID())
                .name("田中太郎")
                .email("tanaka@example.com")
                .password("hashed-password")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(false)
                .hireDate(LocalDate.of(2024, 4, 1))
                .annualLeaveBalance(new BigDecimal("20.0"))
                .build();
        em.persist(employee);
        em.flush();
    }

    @Test
    @DisplayName("有給休暇申請を永続化して取得できる")
    void save_validLeaveRequest_canBeRetrieved() {
        // Arrange
        var request = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 15))
                .endDate(LocalDate.of(2026, 7, 18))
                .leaveType(LeaveType.FULL_DAY)
                .status(LeaveStatus.PENDING)
                .daysUsed(new BigDecimal("4.0"))
                .build();

        // Act
        repository.save(request);
        em.flush();
        em.clear();

        // Assert
        var found = repository.findById(request.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getStartDate()).isEqualTo(LocalDate.of(2026, 7, 15));
        assertThat(found.get().getEndDate()).isEqualTo(LocalDate.of(2026, 7, 18));
        assertThat(found.get().getLeaveType()).isEqualTo(LeaveType.FULL_DAY);
        assertThat(found.get().getDaysUsed()).isEqualByComparingTo(new BigDecimal("4.0"));
    }

    @Test
    @DisplayName("半休（AM）を単日で申請できる")
    void save_amHalfSingleDay_succeeds() {
        // Arrange
        var request = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 15))
                .endDate(LocalDate.of(2026, 7, 15))
                .leaveType(LeaveType.AM_HALF)
                .status(LeaveStatus.PENDING)
                .daysUsed(new BigDecimal("0.5"))
                .build();

        // Act
        repository.save(request);
        em.flush();

        // Assert
        var found = repository.findById(request.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getLeaveType()).isEqualTo(LeaveType.AM_HALF);
        assertThat(found.get().getDaysUsed()).isEqualByComparingTo(new BigDecimal("0.5"));
    }

    @Test
    @DisplayName("半休で期間指定するとDB制約エラーになる")
    void save_halfDayWithDateRange_throwsException() {
        // Arrange
        var request = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 15))
                .endDate(LocalDate.of(2026, 7, 16))
                .leaveType(LeaveType.AM_HALF)
                .status(LeaveStatus.PENDING)
                .daysUsed(new BigDecimal("1.0"))
                .build();

        // Act & Assert
        repository.save(request);
        assertThatThrownBy(() -> em.flush())
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("終了日が開始日より前だとDB制約エラーになる")
    void save_endDateBeforeStartDate_throwsException() {
        // Arrange
        var request = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 18))
                .endDate(LocalDate.of(2026, 7, 15))
                .leaveType(LeaveType.FULL_DAY)
                .status(LeaveStatus.PENDING)
                .daysUsed(new BigDecimal("4.0"))
                .build();

        // Act & Assert
        repository.save(request);
        assertThatThrownBy(() -> em.flush())
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("申請者IDで申請一覧を取得できる")
    void findByRequesterId_existingRequests_returnsList() {
        // Arrange
        em.persist(buildFullDayRequest(employee, LocalDate.of(2026, 7, 15), LeaveStatus.PENDING));
        em.persist(buildHalfDayRequest(employee, LocalDate.of(2026, 7, 20), LeaveStatus.APPROVED));
        em.flush();

        // Act
        var result = repository.findByRequesterId(employee.getId());

        // Assert
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("申請者IDとステータスでフィルタできる")
    void findByRequesterIdAndStatus_filterByPending_returnsFiltered() {
        // Arrange
        em.persist(buildFullDayRequest(employee, LocalDate.of(2026, 7, 15), LeaveStatus.PENDING));
        em.persist(buildHalfDayRequest(employee, LocalDate.of(2026, 7, 20), LeaveStatus.APPROVED));
        em.flush();

        // Act
        var result = repository.findByRequesterIdAndStatus(employee.getId(), LeaveStatus.PENDING);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(LeaveStatus.PENDING);
    }

    private LeaveRequest buildFullDayRequest(Employee emp, LocalDate date, LeaveStatus status) {
        return LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(emp)
                .startDate(date)
                .endDate(date)
                .leaveType(LeaveType.FULL_DAY)
                .status(status)
                .daysUsed(new BigDecimal("1.0"))
                .build();
    }

    private LeaveRequest buildHalfDayRequest(Employee emp, LocalDate date, LeaveStatus status) {
        return LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(emp)
                .startDate(date)
                .endDate(date)
                .leaveType(LeaveType.AM_HALF)
                .status(status)
                .daysUsed(new BigDecimal("0.5"))
                .build();
    }
}
