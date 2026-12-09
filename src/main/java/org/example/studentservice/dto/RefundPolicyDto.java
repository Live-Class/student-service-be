package org.example.studentservice.dto;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Full refund until this time (cutoffHours before the start). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundPolicyDto {

    private int cutoffHours;

    private Instant fullRefundUntil;
}
