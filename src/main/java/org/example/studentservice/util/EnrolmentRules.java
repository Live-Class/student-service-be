package org.example.studentservice.util;

import java.time.Duration;
import java.time.Instant;

import org.example.studentservice.enums.Availability;
import org.example.studentservice.enums.ClassStatus;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.Enrolment;

/** The rules from the designs as plain functions (no database), so they are easy to unit-test. */
public final class EnrolmentRules {

    private EnrolmentRules() {
    }

    public static Instant endsAt(ClassOffering offering) {
        return offering.getStartsAt().plusSeconds(offering.getDurationMinutes() * 60L);
    }

    public static int seatsLeft(ClassOffering offering) {
        return Math.max(0, offering.getMaxSeats() - offering.getSeatsTaken());
    }

    public static boolean isFull(ClassOffering offering) {
        return seatsLeft(offering) == 0;
    }

    /** "Cancel up to 2 hours before the class starts for a full refund." */
    public static Instant fullRefundUntil(ClassOffering offering) {
        return offering.getStartsAt().minus(Duration.ofHours(offering.getRefundCutoffHours()));
    }

    public static boolean refundable(ClassOffering offering, Instant now) {
        return !now.isAfter(fullRefundUntil(offering));
    }

    public static boolean hasStarted(ClassOffering offering, Instant now) {
        return !now.isBefore(offering.getStartsAt());
    }

    public static boolean hasEnded(ClassOffering offering, Instant now) {
        return offering.getStatus() == ClassStatus.COMPLETED || !now.isBefore(endsAt(offering));
    }

    /** New seats can be taken only for published classes that haven't started. */
    public static boolean openForEnrolment(ClassOffering offering, Instant now) {
        return offering.getStatus() == ClassStatus.PUBLISHED && !hasStarted(offering, now);
    }

    public static Instant joinOpensAt(ClassOffering offering, Duration joinOpensBefore) {
        return offering.getStartsAt().minus(joinOpensBefore);
    }

    /** "The Join button turns blue 5 minutes before the start." Students can rejoin until the class ends. */
    public static boolean canJoin(Enrolment enrolment, ClassOffering offering, Instant now, Duration joinOpensBefore) {
        return enrolment != null && enrolment.getStatus() == EnrolmentStatus.CONFIRMED
                && offering.getStatus() == ClassStatus.PUBLISHED
                && !now.isBefore(joinOpensAt(offering, joinOpensBefore))
                && now.isBefore(endsAt(offering));
    }

    /** "Only students who attended can leave a review", once the class is over. */
    public static boolean canReview(Enrolment enrolment, ClassOffering offering, Instant now) {
        return enrolment != null && enrolment.getStatus() == EnrolmentStatus.CONFIRMED
                && enrolment.getAttendedAt() != null && hasEnded(offering, now);
    }

    public static Availability availability(ClassOffering offering, Instant now, int fewSeatsLeft) {
        if (offering.getStatus() == ClassStatus.CANCELLED) {
            return Availability.CANCELLED;
        }
        if (hasEnded(offering, now)) {
            return Availability.ENDED;
        }
        if (hasStarted(offering, now)) {
            return Availability.STARTED;
        }
        if (isFull(offering)) {
            return Availability.FULL;
        }
        return seatsLeft(offering) <= fewSeatsLeft ? Availability.FEW_LEFT : Availability.OPEN;
    }

    /**
     * Why no new seat can be taken (a message key), or null when the class is open: cancelled by the teacher,
     * already started, or completed.
     */
    public static String closedMessageKey(ClassOffering offering, Instant now) {
        if (offering.getStatus() == ClassStatus.CANCELLED) {
            return "student.class.cancelled";
        }
        if (offering.getStatus() == ClassStatus.COMPLETED || hasStarted(offering, now)) {
            return "student.class.already.started";
        }
        return null;
    }

    /** "Rohan Kumar" becomes "Rohan K." (how students appear on public reviews). */
    public static String publicName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return "Student";
        }
        String[] parts = displayName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0];
        }
        return parts[0] + " " + Character.toUpperCase(parts[parts.length - 1].charAt(0)) + ".";
    }
}
