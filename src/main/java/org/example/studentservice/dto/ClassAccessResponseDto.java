package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.EnrolmentStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What the waiting room and the class-ended page need: can I join, review, ... */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassAccessResponseDto {

    private UUID classId;

    private UUID enrolmentId;

    private EnrolmentStatus enrolmentStatus;

    private boolean enrolled;

    private boolean canJoin;

    private Instant joinOpensAt;

    private Instant startsAt;

    private Instant endsAt;

    private boolean attended;

    private boolean canReview;

    private boolean reviewed;

    private boolean clipsAllowed;

    private Integer waitlistPosition;
}
