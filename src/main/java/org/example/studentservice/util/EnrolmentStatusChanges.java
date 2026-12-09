package org.example.studentservice.util;

import java.time.Instant;

import org.example.studentservice.enums.CancelledBy;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.models.Enrolment;

/** The only ways an enrolment's status changes, so every change also sets the matching fields. */
public final class EnrolmentStatusChanges {

    private EnrolmentStatusChanges() {
    }

    public static void confirm(Enrolment enrolment, String paymentId, Instant now) {
        enrolment.setStatus(EnrolmentStatus.CONFIRMED);
        enrolment.setPaymentId(paymentId);
        enrolment.setConfirmedAt(now);
        enrolment.setHoldExpiresAt(null);
        enrolment.setUpdatedAt(now);
    }

    public static void cancel(Enrolment enrolment, CancelledBy cancelledBy, boolean refundDue, Instant now) {
        enrolment.setStatus(EnrolmentStatus.CANCELLED);
        enrolment.setCancelledBy(cancelledBy);
        enrolment.setRefundDue(refundDue);
        enrolment.setCancelledAt(now);
        enrolment.setHoldExpiresAt(null);
        enrolment.setUpdatedAt(now);
    }

    public static void paymentFailed(Enrolment enrolment, Instant now) {
        enrolment.setStatus(EnrolmentStatus.PAYMENT_FAILED);
        enrolment.setHoldExpiresAt(null);
        enrolment.setUpdatedAt(now);
    }
}
