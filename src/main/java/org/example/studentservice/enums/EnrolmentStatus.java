package org.example.studentservice.enums;

import java.util.List;

/**
 * <pre>
 * PENDING_PAYMENT --payment succeeded--> CONFIRMED --student/teacher cancels--> CANCELLED
 *       |--hold ran out--> EXPIRED
 *       |--payment failed--> PAYMENT_FAILED
 *       '--student cancels--> CANCELLED
 * </pre>
 */
public enum EnrolmentStatus {

    PENDING_PAYMENT,

    CONFIRMED,

    CANCELLED,

    EXPIRED,

    PAYMENT_FAILED;

    /** The statuses that hold a seat. */
    public static final List<EnrolmentStatus> ACTIVE = List.of(PENDING_PAYMENT, CONFIRMED);
}
