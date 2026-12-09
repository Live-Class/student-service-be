package org.example.studentservice.dto;

import java.util.UUID;

import com.live_class_backend.commons.pagination.PageResponse;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Reviews on the teacher profile, newest first, with the average rating. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeacherReviewsResponseDto {

    private UUID teacherId;

    private double average;

    private long count;

    private PageResponse<ReviewResponseDto> reviews;
}
