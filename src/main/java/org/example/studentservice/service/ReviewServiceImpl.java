package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.example.studentservice.dto.ReviewRequestDto;
import org.example.studentservice.dto.ReviewResponseDto;
import org.example.studentservice.dto.TeacherReviewsResponseDto;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.interfaces.ReviewService;
import org.example.studentservice.mapper.ReviewMapper;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.Enrolment;
import org.example.studentservice.models.Review;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.ReviewRepository;
import org.example.studentservice.util.CurrentStudent;
import org.example.studentservice.util.EnrolmentRules;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.exception.ExceptionUtils;
import com.live_class_backend.commons.pagination.PageResponse;
import com.live_class_backend.commons.pagination.Pageables;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/** "Rate this class". Only students who attended can leave a review, once the class has ended. */
@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "rating");

    private static final String ALREADY_REVIEWED = "student.review.already.exists";

    private final ReviewRepository reviewRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final ClassOfferingRepository classOfferingRepository;

    private final StudentProfileServiceImpl studentProfileService;

    private final ClassCatalogServiceImpl classCatalogService;

    private final ReviewMapper reviewMapper;

    private final Clock clock;

    @Override
    public Mono<ReviewResponseDto> createReview(UUID classId, ReviewRequestDto reviewRequestDto) {
        Instant now = clock.instant();
        return CurrentStudent.id().flatMap(studentId -> classOfferingRepository.findById(classId)
                        .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, "student.class.not.found"))
                        .flatMap(offering -> findAttendedEnrolment(classId, studentId)
                                .flatMap(enrolment -> {
                                    if (!EnrolmentRules.hasEnded(offering, now)) {
                                        return ExceptionUtils.<Review>withLocalizedError(HttpStatus.CONFLICT,
                                                "student.class.not.finished");
                                    }
                                    return reviewRepository.existsByEnrolmentId(enrolment.getId())
                                            .flatMap(alreadyReviewed -> alreadyReviewed
                                                    ? ExceptionUtils.<Review>withLocalizedError(HttpStatus.CONFLICT,
                                                            ALREADY_REVIEWED)
                                                    : saveReview(enrolment, offering, reviewRequestDto, now));
                                })))
                // Two submits at the same time: the unique index on enrolment_id stops the second one.
                .onErrorMap(DuplicateKeyException.class,
                        ex -> ExceptionUtils.localizedException(HttpStatus.CONFLICT, ALREADY_REVIEWED))
                .map(reviewMapper::reviewToReviewResponseDto);
    }

    @Override
    public Mono<TeacherReviewsResponseDto> getTeacherReviews(UUID teacherId, Pageable pageable) {
        Pageable safePageable = Pageables.withAllowedSort(pageable, SORTABLE_FIELDS,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Mono<PageResponse<ReviewResponseDto>> page = PageResponse.of(
                reviewRepository.findAllByTeacherId(teacherId, safePageable).map(reviewMapper::reviewToReviewResponseDto),
                reviewRepository.countByTeacherId(teacherId), safePageable);
        return Mono.zip(classCatalogService.getTeacherRating(teacherId), page)
                .map(ratingAndPage -> TeacherReviewsResponseDto.builder()
                        .teacherId(teacherId)
                        .average(ratingAndPage.getT1().getAverage())
                        .count(ratingAndPage.getT1().getCount())
                        .reviews(ratingAndPage.getT2())
                        .build());
    }

    /** The student's confirmed enrolment in which they joined the live class. */
    private Mono<Enrolment> findAttendedEnrolment(UUID classId, UUID studentId) {
        return enrolmentRepository.findFirstByClassIdAndStudentIdOrderByCreatedAtDesc(classId, studentId)
                .filter(enrolment -> enrolment.getStatus() == EnrolmentStatus.CONFIRMED
                        && enrolment.getAttendedAt() != null)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.FORBIDDEN, "student.review.not.allowed"));
    }

    private Mono<Review> saveReview(Enrolment enrolment, ClassOffering offering, ReviewRequestDto request,
            Instant now) {
        return studentProfileService.findProfile(enrolment.getStudentId())
                .map(profile -> EnrolmentRules.publicName(profile.getDisplayName()))
                .defaultIfEmpty("Student")
                .flatMap(reviewerName -> reviewRepository.save(Review.builder()
                        .enrolmentId(enrolment.getId())
                        .classId(offering.getId())
                        .teacherId(offering.getTeacherId())
                        .studentId(enrolment.getStudentId())
                        .reviewerName(reviewerName)
                        .rating(request.getRating().shortValue())
                        .comment(request.getComment() == null || request.getComment().isBlank() ? null
                                : request.getComment().trim())
                        .createdAt(now)
                        .build()));
    }
}
