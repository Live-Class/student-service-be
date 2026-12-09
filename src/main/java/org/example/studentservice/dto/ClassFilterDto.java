package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Filters of the Browse page; all optional. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassFilterDto {

    private String subject;

    private String grade;

    private String language;

    private UUID teacherId;

    private Instant from;

    private Instant to;
}
