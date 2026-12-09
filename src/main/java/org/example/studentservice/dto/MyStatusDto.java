package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.EnrolmentStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The signed-in student's relation to a class (null when signed out or not involved). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyStatusDto {

    private UUID enrolmentId;

    private EnrolmentStatus enrolmentStatus;

    private Instant holdExpiresAt;

    private Integer waitlistPosition;
}
