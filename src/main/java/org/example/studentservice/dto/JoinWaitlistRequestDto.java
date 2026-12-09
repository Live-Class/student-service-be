package org.example.studentservice.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /api/students/me/waitlist. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JoinWaitlistRequestDto {

    @NotNull
    private UUID classId;
}
