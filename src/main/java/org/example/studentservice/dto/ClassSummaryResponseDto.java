package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.Availability;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A class card on Browse, My classes and the waitlist. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassSummaryResponseDto {

    private UUID id;

    private String title;

    private String subject;

    private String grade;

    private String language;

    private Instant startsAt;

    private Instant endsAt;

    private int durationMinutes;

    private TeacherDto teacher;

    private PriceDto price;

    private SeatsDto seats;

    private Availability availability;

    private MyStatusDto me;
}
