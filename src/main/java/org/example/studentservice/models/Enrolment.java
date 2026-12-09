package org.example.studentservice.models;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.CancelledBy;
import org.example.studentservice.enums.EnrolmentStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A student's seat in a class: held while paying, then confirmed, cancelled or expired. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "enrolments")
public class Enrolment {

    @Id
    private UUID id;

    private UUID classId;

    private UUID studentId;

    private EnrolmentStatus status;

    private long amountMinor;

    private String currency;

    /** Pay before this time, otherwise the seat is released (PENDING_PAYMENT only). */
    private Instant holdExpiresAt;

    private String paymentId;

    private Instant confirmedAt;

    private Instant cancelledAt;

    private CancelledBy cancelledBy;

    private boolean refundDue;

    private Instant attendedAt;

    private Instant createdAt;

    private Instant updatedAt;
}
