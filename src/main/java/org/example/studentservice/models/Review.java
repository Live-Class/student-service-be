package org.example.studentservice.models;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** "Rate this class": one review per attended enrolment, shown on the teacher's profile. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "reviews")
public class Review {

    @Id
    private UUID id;

    private UUID enrolmentId;

    private UUID classId;

    private UUID teacherId;

    private UUID studentId;

    /** "Rohan K." */
    private String reviewerName;

    private short rating;

    private String comment;

    private Instant createdAt;
}
