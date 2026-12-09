package org.example.studentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Average rating of a teacher and the number of reviews. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherRatingDto {

    private double average;

    private long count;
}
