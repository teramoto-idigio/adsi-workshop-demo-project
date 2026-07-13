package com.example.attendance.attendance.dto;

import jakarta.validation.constraints.Size;

public record MemoUpdateRequest(
    @Size(max = 50) String workType,
    @Size(max = 200) String memo
) {
}
