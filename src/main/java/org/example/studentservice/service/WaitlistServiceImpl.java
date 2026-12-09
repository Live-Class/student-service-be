package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.example.studentservice.dto.JoinWaitlistRequestDto;
import org.example.studentservice.dto.MyStatusDto;
import org.example.studentservice.dto.WaitlistResponseDto;
import org.example.studentservice.enums.WaitlistStatus;
import org.example.studentservice.interfaces.WaitlistService;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.WaitlistEntry;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.WaitlistRepository;
import org.example.studentservice.util.CurrentStudent;
import org.example.studentservice.util.EnrolmentRules;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;

import com.live_class_backend.commons.exception.ExceptionUtils;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * "Full, join waitlist". When a seat becomes free the first waiting student is told (event
 * WAITLIST_SEAT_AVAILABLE, for notification-service) and can enrol as usual; seats are not reserved for them.
 */
@Service
@RequiredArgsConstructor
public class WaitlistServiceImpl implements WaitlistService {

    private final ClassOfferingRepository classOfferingRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final WaitlistRepository waitlistRepository;

    private final ClassCatalogServiceImpl classCatalogService;

    private final TransactionalOperator transactionalOperator;

    private final Clock clock;

    @Override
    public Mono<WaitlistResponseDto> joinWaitlist(JoinWaitlistRequestDto joinWaitlistRequestDto) {
        UUID classId = joinWaitlistRequestDto.getClassId();
        return CurrentStudent.id().flatMap(studentId -> {
            Instant now = clock.instant();
            // The class row lock makes "is it full?" and "join" one step, like enrolling.
            Mono<WaitlistEntry> work = classOfferingRepository.lockById(classId)
                    .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, "student.class.not.found"))
                    .flatMap(offering -> checkCanJoin(offering, now))
                    .flatMap(offering -> enrolmentRepository.lockActive(classId, studentId)
                            // Enrolled, or already holding a seat while paying.
                            .flatMap(enrolment -> ExceptionUtils.<WaitlistEntry>withLocalizedError(HttpStatus.CONFLICT,
                                    "student.enrolment.already.exists"))
                            .switchIfEmpty(Mono.defer(() -> addToWaitlist(classId, studentId, now))));
            return transactionalOperator.transactional(work).flatMap(this::toResponse);
        });
    }

    @Override
    public Mono<List<WaitlistResponseDto>> getMyWaitlist() {
        return CurrentStudent.id().flatMap(studentId -> waitlistRepository
                .findAllByStudentIdAndStatusInOrderByCreatedAtAsc(studentId, WaitlistStatus.ACTIVE)
                .concatMap(this::toResponse)
                .collectList());
    }

    @Override
    public Mono<Void> leaveWaitlist(UUID classId) {
        return CurrentStudent.id()
                .flatMap(studentId -> waitlistRepository.leave(classId, studentId))
                .flatMap(rowsChanged -> rowsChanged == 0
                        ? ExceptionUtils.<Void>withLocalizedError(HttpStatus.NOT_FOUND, "student.waitlist.not.joined")
                        : Mono.empty());
    }

    /** Only a full class that hasn't started has a waitlist. */
    private Mono<ClassOffering> checkCanJoin(ClassOffering offering, Instant now) {
        String closedMessageKey = EnrolmentRules.closedMessageKey(offering, now);
        if (closedMessageKey != null) {
            return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, closedMessageKey);
        }
        if (!EnrolmentRules.isFull(offering)) {
            return ExceptionUtils.withLocalizedError(HttpStatus.CONFLICT, "student.class.not.full");
        }
        return Mono.just(offering);
    }

    private Mono<WaitlistEntry> addToWaitlist(UUID classId, UUID studentId, Instant now) {
        return waitlistRepository.findFirstByClassIdAndStudentIdAndStatusIn(classId, studentId, WaitlistStatus.ACTIVE)
                .flatMap(existing -> ExceptionUtils.<WaitlistEntry>withLocalizedError(HttpStatus.CONFLICT,
                        "student.waitlist.already.joined"))
                .switchIfEmpty(Mono.defer(() -> waitlistRepository.save(WaitlistEntry.builder()
                        .classId(classId)
                        .studentId(studentId)
                        .status(WaitlistStatus.WAITING)
                        .createdAt(now)
                        .build())));
    }

    private Mono<WaitlistResponseDto> toResponse(WaitlistEntry entry) {
        Instant now = clock.instant();
        return Mono.zip(waitlistRepository.positionOf(entry), classOfferingRepository.findById(entry.getClassId()))
                .map(positionAndClass -> {
                    int position = positionAndClass.getT1().intValue();
                    MyStatusDto me = MyStatusDto.builder().waitlistPosition(position).build();
                    return WaitlistResponseDto.builder()
                            .classId(entry.getClassId())
                            .position(position)
                            .status(entry.getStatus())
                            .joinedAt(entry.getCreatedAt())
                            .notifiedAt(entry.getNotifiedAt())
                            .liveClass(classCatalogService.toSummary(positionAndClass.getT2(), me, now))
                            .build();
                });
    }
}
