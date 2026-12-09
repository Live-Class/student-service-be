package org.example.studentservice.interfaces;

import java.util.UUID;

import org.example.studentservice.dto.ReviewRequestDto;
import org.example.studentservice.dto.ReviewResponseDto;
import org.example.studentservice.dto.TeacherReviewsResponseDto;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

/** "Rate this class" and the reviews on a teacher's profile. */
@Tag(name = "Reviews")
@RestController
@RequestMapping("/api/students")
public interface ReviewService {

    @Operation(summary = "Review a class I attended, once it has ended (one review per class)")
    @PostMapping("/me/classes/{classId}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    Mono<ReviewResponseDto> createReview(@PathVariable UUID classId,
            @Valid @RequestBody ReviewRequestDto reviewRequestDto);

    @Operation(summary = "Public: a teacher's reviews, newest first, with the average rating")
    @GetMapping("/teachers/{teacherId}/reviews")
    Mono<TeacherReviewsResponseDto> getTeacherReviews(@PathVariable UUID teacherId, Pageable pageable);
}
