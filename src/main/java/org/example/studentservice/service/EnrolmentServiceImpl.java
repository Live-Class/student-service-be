package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.example.studentservice.config.StudentProperties;
import org.example.studentservice.dto.CancelEnrolmentRequestDto;
import org.example.studentservice.dto.ClassAccessResponseDto;
import org.example.studentservice.dto.EnrolRequestDto;
import org.example.studentservice.dto.EnrolmentResponseDto;
import org.example.studentservice.enums.CancelledBy;
import org.example.studentservice.enums.EnrolmentScope;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.enums.WaitlistStatus;
import org.example.studentservice.interfaces.EnrolmentService;
import org.example.studentservice.mapper.EnrolmentMapper;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.Enrolment;
import org.example.studentservice.publisher.EnrolmentEventPublisher;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.ReviewRepository;
import org.example.studentservice.repository.WaitlistRepository;
import org.example.studentservice.util.CurrentStudent;
import org.example.studentservice.util.EnrolmentRules;
import org.example.studentservice.util.EnrolmentStatusChanges;
import org.example.studentservice.util.TransactionResult;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.events.AttendanceEvent;
import com.live_class_backend.commons.events.EnrolmentEvent;
import com.live_class_backend.commons.events.PaymentEvent;
import com.live_class_backend.commons.exception.ExceptionUtils;
import com.live_class_backend.commons.pagination.PageResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Seat holds, enrolments and their payment. "Enrolment is created only after payment succeeds": enrolling first
 * holds a seat for 10 minutes (PENDING_PAYMENT); payment-service then confirms it (CONFIRMED) or the hold runs
 * out (EXPIRED) and the seat goes to the next student.
 *
 * <p>Every change that touches seats locks the class row first, then the enrolment, so two students can never
 * get the last seat.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnrolmentServiceImpl implements EnrolmentService {

    private static final String CLASS_NOT_FOUND = "student.class.not.found";

    private static final String ENROLMENT_NOT_FOUND = "student.enrolment.not.found";

    private final ClassOfferingRepository classOfferingRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final WaitlistRepository waitlistRepository;

    private final ReviewRepository reviewRepository;

    private final SeatService seatService;

    private final ClassCatalogServiceImpl classCatalogService;

    private final ProcessedEventService processedEventService;

    private final EnrolmentEventPublisher enrolmentEventPublisher;

    private final EnrolmentMapper enrolmentMapper;

    private final StudentProperties studentProperties;

    private final Clock clock;

    // ------------------------------------------------------------------ routes

    @Override
    public Mono<EnrolmentResponseDto> createEnrolment(EnrolRequestDto enrolRequestDto) {
        return CurrentStudent.id().flatMap(studentId -> holdSeat(studentId, enrolRequestDto.getClassId()));
    }

    @Override
    public Mono<PageResponse<EnrolmentResponseDto>> getMyEnrolments(String scope, Pageable pageable) {
        EnrolmentScope enrolmentScope;
        try {
            enrolmentScope = EnrolmentScope.valueOf(scope.trim().toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException ex) {
            return ExceptionUtils.withLocalizedError(HttpStatus.BAD_REQUEST, "student.scope.invalid");
        }
        return CurrentStudent.id().flatMap(studentId -> listEnrolments(studentId, enrolmentScope, pageable));
    }

    @Override
    public Mono<EnrolmentResponseDto> getEnrolmentById(UUID enrolmentId) {
        return CurrentStudent.id().flatMap(studentId -> getEnrolmentForStudent(studentId, enrolmentId));
    }

    @Override
    public Mono<EnrolmentResponseDto> cancelEnrolment(UUID enrolmentId,
            CancelEnrolmentRequestDto cancelEnrolmentRequestDto) {
        boolean acceptNoRefund = cancelEnrolmentRequestDto != null
                && Boolean.TRUE.equals(cancelEnrolmentRequestDto.getAcceptNoRefund());
        return CurrentStudent.id().flatMap(studentId -> cancelByStudent(studentId, enrolmentId, acceptNoRefund));
    }

    @Override
    public Mono<ClassAccessResponseDto> getClassAccess(UUID classId) {
        return CurrentStudent.id().flatMap(studentId -> buildClassAccess(studentId, classId));
    }

    // ------------------------------------------------------------------ enrol (hold a seat)

    /** Holds a seat while the student pays. Calling it again during the hold returns the same hold. */
    private Mono<EnrolmentResponseDto> holdSeat(UUID studentId, UUID classId) {
        Instant now = clock.instant();
        Mono<TransactionResult<Enrolment>> work = classOfferingRepository.lockById(classId)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, CLASS_NOT_FOUND))
                // Holds that already ran out must not block this student from the seat.
                .flatMap(offering -> seatService.releaseExpiredHolds(offering, now)
                        .flatMap(releasedEvents -> holdSeatInLockedClass(offering, studentId, now)
                                .map(result -> TransactionResult.of(result.getValue(),
                                        TransactionResult.concat(releasedEvents, result.getEvents())))));
        return enrolmentEventPublisher.publishAfterCommit(work).flatMap(this::toResponse);
    }

    private Mono<TransactionResult<Enrolment>> holdSeatInLockedClass(ClassOffering offering, UUID studentId,
            Instant now) {
        return enrolmentRepository.lockActive(offering.getId(), studentId)
                .flatMap(existing -> existing.getStatus() == EnrolmentStatus.CONFIRMED
                        ? ExceptionUtils.<TransactionResult<Enrolment>>withLocalizedError(HttpStatus.CONFLICT,
                                "student.enrolment.already.exists")
                        // A retry while paying: give back the same hold.
                        : Mono.just(TransactionResult.of(existing)))
                .switchIfEmpty(Mono.defer(() -> createSeatHold(offering, studentId, now)));
    }

    private Mono<TransactionResult<Enrolment>> createSeatHold(ClassOffering offering, UUID studentId, Instant now) {
        String closedMessageKey = EnrolmentRules.closedMessageKey(offering, now);
        if (closedMessageKey != null) {
            return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, closedMessageKey);
        }
        if (EnrolmentRules.isFull(offering)) {
            return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, "student.class.full");
        }
        Enrolment enrolment = Enrolment.builder()
                .classId(offering.getId())
                .studentId(studentId)
                .status(EnrolmentStatus.PENDING_PAYMENT)
                .amountMinor(offering.getPriceMinor())
                .currency(offering.getCurrency())
                .holdExpiresAt(now.plus(studentProperties.getSeatHold()))
                .createdAt(now)
                .updatedAt(now)
                .build();
        return enrolmentRepository.save(enrolment)
                .flatMap(saved -> seatService.takeSeat(offering)
                        // If the student was on the waitlist, they got their seat.
                        .then(waitlistRepository.markEnrolled(offering.getId(), studentId))
                        .thenReturn(TransactionResult.of(saved, List.of(
                                EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.SEAT_HELD, saved, now)))));
    }

    // ------------------------------------------------------------------ cancel

    /**
     * Cancels a seat hold or an enrolment. A paid enrolment cancelled after the class's refund cutoff isn't
     * refunded, so the student must confirm with acceptNoRefund.
     */
    private Mono<EnrolmentResponseDto> cancelByStudent(UUID studentId, UUID enrolmentId, boolean acceptNoRefund) {
        Instant now = clock.instant();
        Mono<TransactionResult<Enrolment>> work = findOwnEnrolment(studentId, enrolmentId)
                // Lock order: the class row first, then the enrolment.
                .flatMap(found -> classOfferingRepository.lockById(found.getClassId()))
                .flatMap(offering -> enrolmentRepository.lockById(enrolmentId)
                        .flatMap(enrolment -> cancelInLockedClass(enrolment, offering, acceptNoRefund, now)));
        return enrolmentEventPublisher.publishAfterCommit(work).flatMap(this::toResponse);
    }

    private Mono<TransactionResult<Enrolment>> cancelInLockedClass(Enrolment enrolment, ClassOffering offering,
            boolean acceptNoRefund, Instant now) {
        boolean refundDue;
        if (enrolment.getStatus() == EnrolmentStatus.PENDING_PAYMENT) {
            refundDue = false;
        }
        else if (enrolment.getStatus() == EnrolmentStatus.CONFIRMED) {
            if (EnrolmentRules.hasStarted(offering, now)) {
                return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, "student.class.already.started");
            }
            refundDue = EnrolmentRules.refundable(offering, now);
            if (!refundDue && !acceptNoRefund) {
                return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, "student.refund.confirmation.required",
                        offering.getRefundCutoffHours());
            }
        }
        else {
            return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, "student.enrolment.not.active");
        }

        EnrolmentStatusChanges.cancel(enrolment, CancelledBy.STUDENT, refundDue, now);
        return enrolmentRepository.save(enrolment)
                .flatMap(saved -> seatService.releaseSeats(offering, 1, now)
                        .map(waitlistEvents -> TransactionResult.of(saved, TransactionResult.concat(
                                List.of(EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.CANCELLED, saved,
                                        now)),
                                waitlistEvents))));
    }

    // ------------------------------------------------------------------ read

    public Mono<EnrolmentResponseDto> getEnrolmentForStudent(UUID studentId, UUID enrolmentId) {
        return findOwnEnrolment(studentId, enrolmentId).flatMap(this::toResponse);
    }

    /** "My classes": upcoming (held or enrolled), past (ended) or cancelled. */
    private Mono<PageResponse<EnrolmentResponseDto>> listEnrolments(UUID studentId, EnrolmentScope scope,
            Pageable pageable) {
        Instant now = clock.instant();
        Pageable page = pageable.isPaged() ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())
                : PageRequest.of(0, 100);
        int limit = page.getPageSize();
        long offset = page.getOffset();

        Flux<Enrolment> enrolments;
        Mono<Long> total;
        switch (scope) {
            case UPCOMING -> {
                enrolments = enrolmentRepository.findUpcoming(studentId, now, limit, offset);
                total = enrolmentRepository.countUpcoming(studentId, now);
            }
            case PAST -> {
                enrolments = enrolmentRepository.findPast(studentId, now, limit, offset);
                total = enrolmentRepository.countPast(studentId, now);
            }
            default -> {
                enrolments = enrolmentRepository.findAllByStudentIdAndStatus(studentId, EnrolmentStatus.CANCELLED,
                        PageRequest.of(page.getPageNumber(), limit, Sort.by(Sort.Direction.DESC, "cancelledAt")));
                total = enrolmentRepository.countByStudentIdAndStatus(studentId, EnrolmentStatus.CANCELLED);
            }
        }
        return enrolments.collectList()
                .flatMap(list -> toResponses(list, now))
                .zipWith(total)
                .map(responsesAndTotal -> PageResponse.of(responsesAndTotal.getT1(), page,
                        responsesAndTotal.getT2()));
    }

    /** Can the student join, review, ...? Used by the waiting room and the class-ended page. */
    private Mono<ClassAccessResponseDto> buildClassAccess(UUID studentId, UUID classId) {
        Instant now = clock.instant();
        return classOfferingRepository.findById(classId)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, CLASS_NOT_FOUND))
                .flatMap(offering -> enrolmentRepository
                        .findFirstByClassIdAndStudentIdOrderByCreatedAtDesc(classId, studentId)
                        .map(Optional::of)
                        .defaultIfEmpty(Optional.empty())
                        .flatMap(latest -> Mono.zip(isReviewed(latest), waitlistPosition(classId, studentId))
                                .map(reviewedAndPosition -> toClassAccess(offering, latest.orElse(null),
                                        reviewedAndPosition.getT1(), reviewedAndPosition.getT2(), now))));
    }

    private ClassAccessResponseDto toClassAccess(ClassOffering offering, Enrolment enrolment, boolean reviewed,
            long waitlistPosition, Instant now) {
        return ClassAccessResponseDto.builder()
                .classId(offering.getId())
                .enrolmentId(enrolment == null ? null : enrolment.getId())
                .enrolmentStatus(enrolment == null ? null : enrolment.getStatus())
                .enrolled(enrolment != null && enrolment.getStatus() == EnrolmentStatus.CONFIRMED)
                .canJoin(EnrolmentRules.canJoin(enrolment, offering, now, studentProperties.getJoinOpensBefore()))
                .joinOpensAt(EnrolmentRules.joinOpensAt(offering, studentProperties.getJoinOpensBefore()))
                .startsAt(offering.getStartsAt())
                .endsAt(EnrolmentRules.endsAt(offering))
                .attended(enrolment != null && enrolment.getAttendedAt() != null)
                .canReview(EnrolmentRules.canReview(enrolment, offering, now) && !reviewed)
                .reviewed(reviewed)
                .clipsAllowed(offering.isClipsAllowed())
                .waitlistPosition(waitlistPosition == 0 ? null : (int) waitlistPosition)
                .build();
    }

    private Mono<Boolean> isReviewed(Optional<Enrolment> enrolment) {
        return enrolment.map(e -> reviewRepository.existsByEnrolmentId(e.getId())).orElse(Mono.just(false));
    }

    /** 0 when the student isn't on the waitlist. */
    private Mono<Long> waitlistPosition(UUID classId, UUID studentId) {
        return waitlistRepository.findFirstByClassIdAndStudentIdAndStatusIn(classId, studentId, WaitlistStatus.ACTIVE)
                .flatMap(waitlistRepository::positionOf)
                .defaultIfEmpty(0L);
    }

    // ------------------------------------------------------------------ events from other services

    /** payment.events from payment-service: the student paid (or the payment failed). */
    public Mono<Void> applyPaymentEvent(PaymentEvent event) {
        Instant now = clock.instant();
        UUID enrolmentId = UUID.fromString(event.enrolmentId());
        Mono<TransactionResult<Boolean>> work = processedEventService.isFirstTime(event.eventId(), now)
                .flatMap(firstTime -> !firstTime ? Mono.just(TransactionResult.of(false))
                        : enrolmentRepository.findById(enrolmentId)
                                // Lock order: the class row first, then the enrolment.
                                .flatMap(found -> classOfferingRepository.lockById(found.getClassId()))
                                .flatMap(offering -> enrolmentRepository.lockById(enrolmentId)
                                        .flatMap(enrolment -> applyPayment(event, enrolment, offering, now)))
                                .switchIfEmpty(Mono.fromSupplier(() -> {
                                    log.warn("Payment {} for unknown enrolment {} ignored", event.paymentId(),
                                            event.enrolmentId());
                                    return TransactionResult.of(false);
                                })));
        return enrolmentEventPublisher.publishAfterCommit(work).then();
    }

    private Mono<TransactionResult<Boolean>> applyPayment(PaymentEvent event, Enrolment enrolment,
            ClassOffering offering, Instant now) {
        if (event.type() == PaymentEvent.Type.FAILED) {
            return applyFailedPayment(enrolment, offering, now);
        }
        return switch (enrolment.getStatus()) {
            // Already handled.
            case CONFIRMED -> Mono.just(TransactionResult.of(true));
            // Normal case. Also when the hold just ran out but the sweep hasn't released it: the seat still counts.
            case PENDING_PAYMENT -> confirm(enrolment, event.paymentId(), now);
            // Paid after the hold was released: take a seat again if one is free, otherwise refund.
            case EXPIRED, PAYMENT_FAILED -> confirmLatePayment(event, enrolment, offering, now);
            // The student cancelled while paying: refund the payment.
            case CANCELLED -> refundPayment(enrolment, event.paymentId(), now);
        };
    }

    private Mono<TransactionResult<Boolean>> applyFailedPayment(Enrolment enrolment, ClassOffering offering,
            Instant now) {
        if (enrolment.getStatus() != EnrolmentStatus.PENDING_PAYMENT) {
            return Mono.just(TransactionResult.of(true));
        }
        EnrolmentStatusChanges.paymentFailed(enrolment, now);
        return enrolmentRepository.save(enrolment)
                .then(seatService.releaseSeats(offering, 1, now))
                .map(waitlistEvents -> TransactionResult.of(true, waitlistEvents));
    }

    private Mono<TransactionResult<Boolean>> confirm(Enrolment enrolment, String paymentId, Instant now) {
        EnrolmentStatusChanges.confirm(enrolment, paymentId, now);
        return enrolmentRepository.save(enrolment).map(saved -> TransactionResult.of(true,
                List.of(EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.CONFIRMED, saved, now))));
    }

    private Mono<TransactionResult<Boolean>> confirmLatePayment(PaymentEvent event, Enrolment enrolment,
            ClassOffering offering, Instant now) {
        return enrolmentRepository.lockActive(offering.getId(), enrolment.getStudentId())
                .map(otherSeat -> true)
                .defaultIfEmpty(false)
                .flatMap(hasOtherSeat -> {
                    boolean seatFree = EnrolmentRules.openForEnrolment(offering, now) && !EnrolmentRules.isFull(offering);
                    if (hasOtherSeat || !seatFree) {
                        log.info("Enrolment {} paid after its hold ended and no seat is free: refund due",
                                enrolment.getId());
                        enrolment.setPaymentId(event.paymentId());
                        EnrolmentStatusChanges.cancel(enrolment, CancelledBy.SYSTEM, true, now);
                        return enrolmentRepository.save(enrolment).map(saved -> TransactionResult.of(true, List.of(
                                EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.CANCELLED, saved, now))));
                    }
                    EnrolmentStatusChanges.confirm(enrolment, event.paymentId(), now);
                    return enrolmentRepository.save(enrolment)
                            .flatMap(saved -> seatService.takeSeat(offering)
                                    .then(waitlistRepository.markEnrolled(offering.getId(), saved.getStudentId()))
                                    .thenReturn(TransactionResult.of(true, List.of(EnrolmentEventPublisher
                                            .enrolmentEvent(EnrolmentEvent.Type.CONFIRMED, saved, now)))));
                });
    }

    private Mono<TransactionResult<Boolean>> refundPayment(Enrolment enrolment, String paymentId, Instant now) {
        enrolment.setPaymentId(paymentId);
        enrolment.setRefundDue(true);
        enrolment.setUpdatedAt(now);
        return enrolmentRepository.save(enrolment).map(saved -> TransactionResult.of(true,
                List.of(EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.CANCELLED, saved, now))));
    }

    /** attendance.events from streaming-service: the student joined the live class. */
    public Mono<Void> applyAttendanceEvent(AttendanceEvent event) {
        Instant now = clock.instant();
        Instant joinedAt = event.occurredAt() == null ? now : event.occurredAt();
        Mono<TransactionResult<Integer>> work = processedEventService.isFirstTime(event.eventId(), now)
                .flatMap(firstTime -> !firstTime ? Mono.just(0)
                        : enrolmentRepository.markAttended(UUID.fromString(event.classId()),
                                UUID.fromString(event.studentId()), joinedAt))
                .map(TransactionResult::of);
        return enrolmentEventPublisher.publishAfterCommit(work)
                .doOnNext(rows -> {
                    if (rows == 0) {
                        log.debug("Attendance of {} in class {} not recorded (not enrolled or duplicate)",
                                event.studentId(), event.classId());
                    }
                })
                .then();
    }

    // ------------------------------------------------------------------ expired seat holds

    /** Releases seat holds that ran out, class by class (each in its own short transaction). */
    public Mono<Integer> releaseExpiredHolds() {
        Instant now = clock.instant();
        return enrolmentRepository.classesWithExpiredHolds(now)
                .concatMap(classId -> enrolmentEventPublisher.publishAfterCommit(classOfferingRepository.lockById(classId)
                                .flatMap(offering -> seatService.releaseExpiredHolds(offering, now))
                                .map(events -> TransactionResult.of(events.size(), events)))
                        .onErrorResume(ex -> {
                            log.warn("Could not release expired holds of class {}: {}", classId, ex.toString());
                            return Mono.just(0);
                        }))
                .reduce(0, Integer::sum);
    }

    // ------------------------------------------------------------------ helpers

    /** Another student's enrolment answers 404 too, so ids can't be probed. */
    private Mono<Enrolment> findOwnEnrolment(UUID studentId, UUID enrolmentId) {
        return enrolmentRepository.findByIdAndStudentId(enrolmentId, studentId)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, ENROLMENT_NOT_FOUND));
    }

    private Mono<EnrolmentResponseDto> toResponse(Enrolment enrolment) {
        return toResponses(List.of(enrolment), clock.instant()).map(responses -> responses.get(0));
    }

    private Mono<List<EnrolmentResponseDto>> toResponses(List<Enrolment> enrolments, Instant now) {
        List<UUID> classIds = enrolments.stream().map(Enrolment::getClassId).toList();
        return classCatalogService.findClassesByIds(classIds)
                .map(classesById -> enrolments.stream()
                        .map(enrolment -> {
                            ClassOffering offering = classesById.get(enrolment.getClassId());
                            return enrolmentMapper.enrolmentToEnrolmentResponseDto(enrolment, offering == null ? null
                                    : classCatalogService.toSummary(offering,
                                            enrolmentMapper.enrolmentToMyStatusDto(enrolment), now));
                        })
                        .toList());
    }
}
