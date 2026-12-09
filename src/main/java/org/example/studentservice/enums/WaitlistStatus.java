package org.example.studentservice.enums;

import java.util.List;

/**
 * WAITING: in the queue. NOTIFIED: told a seat is free (stays in the queue until they enrol).
 * LEFT: the student left the waitlist. ENROLLED: got a seat. CLOSED: the class was cancelled or started.
 */
public enum WaitlistStatus {

    WAITING,

    NOTIFIED,

    LEFT,

    ENROLLED,

    CLOSED;

    /** The statuses that still count as "on the waitlist". */
    public static final List<WaitlistStatus> ACTIVE = List.of(WAITING, NOTIFIED);
}
