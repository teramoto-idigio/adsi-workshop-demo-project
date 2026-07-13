package com.example.attendance.leave.controller;

import com.example.attendance.common.config.CorsConfig;
import com.example.attendance.common.config.SecurityConfig;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.service.LeaveService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
    controllers = LeaveController.class,
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = {SecurityConfig.class, CorsConfig.class}
    )
)
@Import(LeaveControllerTest.TestSecurityConfig.class)
@ActiveProfiles("test")
class LeaveControllerTest {

    @org.springframework.boot.test.context.TestConfiguration
    static class TestSecurityConfig {
        @Bean
        public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LeaveService leaveService;

    private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MANAGER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID LEAVE_ID = UUID.fromString("00000000-0000-0000-0000-000000000010");

    @Test
    @DisplayName("POST /api/leaves は201を返す")
    void create_validRequest_returns201() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 18),
                LeaveType.FULL_DAY, new BigDecimal("4.0"),
                LeaveStatus.PENDING, null, null, 0L,
                Instant.parse("2026-07-13T10:00:00Z")
        );
        when(leaveService.create(any())).thenReturn(response);

        var body = """
                {
                    "requesterId": "00000000-0000-0000-0000-000000000001",
                    "startDate": "2026-07-15",
                    "endDate": "2026-07-18",
                    "leaveType": "FULL_DAY"
                }
                """;

        // Act & Assert
        mockMvc.perform(post("/api/leaves")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(LEAVE_ID.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.daysUsed").value(4.0));
    }

    @Test
    @DisplayName("GET /api/leaves は200を返す")
    void findByRequester_validRequest_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 15),
                LeaveType.AM_HALF, new BigDecimal("0.5"),
                LeaveStatus.APPROVED, "佐藤次郎", null, 1L,
                Instant.parse("2026-07-13T10:00:00Z")
        );
        when(leaveService.findByRequester(eq(EMPLOYEE_ID), any())).thenReturn(List.of(response));

        // Act & Assert
        mockMvc.perform(get("/api/leaves")
                        .param("requesterId", EMPLOYEE_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(LEAVE_ID.toString()))
                .andExpect(jsonPath("$[0].leaveType").value("AM_HALF"));
    }

    @Test
    @DisplayName("GET /api/leaves/pending は200を返す")
    void findPending_validManager_returns200() throws Exception {
        // Arrange
        var response = new PendingLeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 18),
                LeaveType.FULL_DAY, new BigDecimal("4.0"), 0L,
                Instant.parse("2026-07-13T10:00:00Z")
        );
        when(leaveService.findPending(MANAGER_ID)).thenReturn(List.of(response));

        // Act & Assert
        mockMvc.perform(get("/api/leaves/pending")
                        .param("managerId", MANAGER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requesterName").value("田中太郎"))
                .andExpect(jsonPath("$[0].daysUsed").value(4.0));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/approve は200を返す")
    void approve_validRequest_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 18),
                LeaveType.FULL_DAY, new BigDecimal("4.0"),
                LeaveStatus.APPROVED, "佐藤次郎", null, 1L,
                Instant.parse("2026-07-13T10:00:00Z")
        );
        when(leaveService.approve(LEAVE_ID, MANAGER_ID, 0L)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(patch("/api/leaves/{id}/approve", LEAVE_ID)
                        .param("approverId", MANAGER_ID.toString())
                        .param("version", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approverName").value("佐藤次郎"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/reject は200を返す")
    void reject_validRequest_returns200() throws Exception {
        // Arrange
        var response = new LeaveResponse(
                LEAVE_ID, EMPLOYEE_ID, "田中太郎",
                LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 15),
                LeaveType.FULL_DAY, new BigDecimal("1.0"),
                LeaveStatus.REJECTED, "佐藤次郎", "繁忙期のため", 1L,
                Instant.parse("2026-07-13T10:00:00Z")
        );
        when(leaveService.reject(eq(LEAVE_ID), eq(MANAGER_ID), any())).thenReturn(response);

        var body = """
                {
                    "reason": "繁忙期のため",
                    "version": 0
                }
                """;

        // Act & Assert
        mockMvc.perform(patch("/api/leaves/{id}/reject", LEAVE_ID)
                        .param("approverId", MANAGER_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("繁忙期のため"));
    }

    @Test
    @DisplayName("GET /api/leaves/balance は200を返す")
    void getBalance_validRequest_returns200() throws Exception {
        // Arrange
        var response = new LeaveBalanceResponse(EMPLOYEE_ID, new BigDecimal("16.0"));
        when(leaveService.getBalance(EMPLOYEE_ID)).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", EMPLOYEE_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value(EMPLOYEE_ID.toString()))
                .andExpect(jsonPath("$.annualLeaveBalance").value(16.0));
    }
}
