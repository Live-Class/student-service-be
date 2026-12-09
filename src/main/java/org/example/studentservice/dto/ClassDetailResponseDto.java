package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.Availability;
import org.example.studentservice.enums.ClassStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The class detail page. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassDetailResponseDto {

    private UUID id;

    private String title;

    private String description;

    private String subject;

    private String grade;

    private String language;

    private ClassStatus status;

    private Instant startsAt;

    private Instant endsAt;

    private int durationMinutes;

    private TeacherDto teacher;

    private PriceDto price;

    private SeatsDto seats;

    private Availability availability;

    private RefundPolicyDto refundPolicy;

    private boolean clipsAllowed;

    private MyStatusDto me;
}
