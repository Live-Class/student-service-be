package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.CancelledBy;
import org.example.studentservice.enums.EnrolmentStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** An enrolment with its class. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrolmentResponseDto {

    private UUID id;

    private EnrolmentStatus status;

    private PriceDto price;

    /** Pay before this time, otherwise the seat is released (PENDING_PAYMENT only). */
    private Instant holdExpiresAt;

    private String paymentId;

    private Instant confirmedAt;

    private Instant cancelledAt;

    private CancelledBy cancelledBy;

    private boolean refundDue;

    private boolean attended;

    private Instant createdAt;

    private ClassSummaryResponseDto liveClass;
}
