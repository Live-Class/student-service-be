package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.WaitlistStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The student's place on a class's waitlist. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaitlistResponseDto {

    private UUID classId;

    private int position;

    private WaitlistStatus status;

    private Instant joinedAt;

    private Instant notifiedAt;

    private ClassSummaryResponseDto liveClass;
}
