package com.example.attendance.attendance.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.employee.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceMemoServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2025-01-15T00:00:00Z");
    private static final ZoneId ZONE_TOKYO = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY_TOKYO = LocalDate.of(2025, 1, 15);

    @Mock
    private AttendanceRecordRepository attendanceRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    private AttendanceServiceImpl service;

    private Employee employee;

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(FIXED_INSTANT, ZONE_TOKYO);
        service = new AttendanceServiceImpl(attendanceRepository, employeeRepository, clock);

        var department = Department.builder()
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
                .build();
    }

    @Nested
    @DisplayName("メモ付き出勤打刻")
    class ClockInWithMemo {

        @Test
        @DisplayName("勤務種別とメモを指定して出勤すると記録される")
        void clockIn_withWorkTypeAndMemo_savesFields() {
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            var result = service.clockIn(employee.getId(), "リモート勤務", "自宅から作業");

            assertThat(result.workType()).isEqualTo("リモート勤務");
            assertThat(result.memo()).isEqualTo("自宅から作業");

            var captor = ArgumentCaptor.forClass(AttendanceRecord.class);
            verify(attendanceRepository).save(captor.capture());
            assertThat(captor.getValue().getWorkType()).isEqualTo("リモート勤務");
            assertThat(captor.getValue().getMemo()).isEqualTo("自宅から作業");
        }

        @Test
        @DisplayName("メモなしで出勤しても正常に記録される")
        void clockIn_withoutMemo_savesNullFields() {
            when(employeeRepository.findById(employee.getId())).thenReturn(Optional.of(employee));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            var result = service.clockIn(employee.getId(), null, null);

            assertThat(result.workType()).isNull();
            assertThat(result.memo()).isNull();
        }
    }

    @Nested
    @DisplayName("メモ付き退勤打刻")
    class ClockOutWithMemo {

        @Test
        @DisplayName("退勤時にメモを指定すると上書きされる")
        void clockOut_withMemo_overwritesFields() {
            var openRecord = AttendanceRecord.builder()
                    .id(UUID.randomUUID())
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .workType("直行")
                    .memo("客先へ直行")
                    .build();
            when(attendanceRepository.findByEmployeeIdAndWorkDateAndClockOutIsNull(employee.getId(), TODAY_TOKYO))
                    .thenReturn(Optional.of(openRecord));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            var result = service.clockOut(employee.getId(), "直帰", "客先から直帰");

            assertThat(result.workType()).isEqualTo("直帰");
            assertThat(result.memo()).isEqualTo("客先から直帰");
        }
    }

    @Nested
    @DisplayName("メモ編集")
    class UpdateMemo {

        @Test
        @DisplayName("既存レコードのメモを更新できる")
        void updateMemo_existingRecord_updatesFields() {
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .clockOut(Instant.parse("2025-01-15T08:00:00Z"))
                    .workType("リモート勤務")
                    .memo("自宅から作業")
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));
            when(attendanceRepository.save(any(AttendanceRecord.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            var result = service.updateMemo(recordId, employee.getId(), "国内出張", "大阪出張");

            assertThat(result.workType()).isEqualTo("国内出張");
            assertThat(result.memo()).isEqualTo("大阪出張");
        }

        @Test
        @DisplayName("メモの最大文字数200文字を超えるとエラー")
        void updateMemo_tooLong_throwsException() {
            var recordId = UUID.randomUUID();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(employee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));

            var longMemo = "あ".repeat(201);

            assertThatThrownBy(
                    () -> service.updateMemo(recordId, employee.getId(), null, longMemo)
            ).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("他人のレコードは編集できない")
        void updateMemo_otherEmployee_throwsException() {
            var recordId = UUID.randomUUID();
            var otherEmployee = Employee.builder()
                    .id(UUID.randomUUID())
                    .name("鈴木花子")
                    .email("suzuki@example.com")
                    .password("hashed")
                    .department(employee.getDepartment())
                    .role(Role.EMPLOYEE)
                    .isManager(false)
                    .hireDate(LocalDate.of(2024, 4, 1))
                    .build();
            var record = AttendanceRecord.builder()
                    .id(recordId)
                    .employee(otherEmployee)
                    .workDate(TODAY_TOKYO)
                    .clockIn(Instant.parse("2025-01-14T23:00:00Z"))
                    .build();
            when(attendanceRepository.findById(recordId)).thenReturn(Optional.of(record));

            assertThatThrownBy(
                    () -> service.updateMemo(recordId, employee.getId(), "リモート勤務", "テスト")
            ).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        }
    }
}
