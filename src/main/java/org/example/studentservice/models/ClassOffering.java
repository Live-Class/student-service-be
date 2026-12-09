package org.example.studentservice.models;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.ClassStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Local copy of a class published by teacher-service. Rows are written only by {@code ClassSyncService}
 * (upsert from class.events); {@code seatsTaken} changes only together with an enrolment, under a row lock.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "class_offerings")
public class ClassOffering {

    @Id
    private UUID id;

    private long version;

    private UUID teacherId;

    private String teacherName;

    private String title;

    private String description;

    private String subject;

    private String grade;

    private String language;

    private Instant startsAt;

    private int durationMinutes;

    private int maxSeats;

    private int seatsTaken;

    private long priceMinor;

    private String currency;

    private int refundCutoffHours;

    private boolean clipsAllowed;

    private ClassStatus status;

    private Instant updatedAt;
}
