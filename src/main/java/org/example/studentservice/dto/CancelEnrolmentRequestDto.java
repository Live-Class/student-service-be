package org.example.studentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** POST /api/students/me/enrolments/{id}/cancel (body optional). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelEnrolmentRequestDto {

    /** Must be true to cancel a paid seat after the refund cutoff. */
    private Boolean acceptNoRefund;
}
