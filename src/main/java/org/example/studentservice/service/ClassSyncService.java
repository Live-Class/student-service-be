package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.example.studentservice.enums.CancelledBy;
import org.example.studentservice.enums.ClassStatus;
import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.publisher.EnrolmentEventPublisher;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.WaitlistRepository;
import org.example.studentservice.util.EnrolmentStatusChanges;
import org.example.studentservice.util.TransactionResult;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.DatabaseClient.GenericExecuteSpec;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.events.ClassEvent;
import com.live_class_backend.commons.events.EnrolmentEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Keeps the local copy of classes in step with teacher-service (class.events). When a teacher cancels a class,
 * every student is cancelled with a refund ("If the teacher cancels, you are refunded automatically").
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClassSyncService {

    /**
     * Insert or update in one statement. The WHERE makes old events (a lower version arriving late) change
     * nothing, so the newest version always wins.
     */
    private static final String UPSERT_CLASS = """
            INSERT INTO class_offerings (id, version, teacher_id, teacher_name, title, description, subject, grade,
                language, starts_at, duration_minutes, max_seats, seats_taken, price_minor, currency,
                refund_cutoff_hours, clips_allowed, status, updated_at)
            VALUES (:id, :version, :teacherId, :teacherName, :title, :description, :subject, :grade,
                :language, :startsAt, :durationMinutes, :maxSeats, 0, :priceMinor, :currency,
                :refundCutoffHours, :clipsAllowed, :status, :updatedAt)
            ON CONFLICT (id) DO UPDATE SET
                version = EXCLUDED.version, teacher_id = EXCLUDED.teacher_id, teacher_name = EXCLUDED.teacher_name,
                title = EXCLUDED.title, description = EXCLUDED.description, subject = EXCLUDED.subject,
                grade = EXCLUDED.grade, language = EXCLUDED.language, starts_at = EXCLUDED.starts_at,
                duration_minutes = EXCLUDED.duration_minutes, max_seats = EXCLUDED.max_seats,
                price_minor = EXCLUDED.price_minor, currency = EXCLUDED.currency,
                refund_cutoff_hours = EXCLUDED.refund_cutoff_hours, clips_allowed = EXCLUDED.clips_allowed,
                status = EXCLUDED.status, updated_at = EXCLUDED.updated_at
            WHERE class_offerings.version < EXCLUDED.version
            """;

    private final DatabaseClient databaseClient;

    private final ClassOfferingRepository classOfferingRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final WaitlistRepository waitlistRepository;

    private final SeatService seatService;

    private final ProcessedEventService processedEventService;

    private final EnrolmentEventPublisher enrolmentEventPublisher;

    private final Clock clock;

    public Mono<Void> applyClassEvent(ClassEvent event) {
        validate(event);
        Instant now = clock.instant();
        UUID classId = UUID.fromString(event.classId());
        Mono<TransactionResult<Void>> work = processedEventService.isFirstTime(event.eventId(), now)
                .flatMap(firstTime -> !firstTime ? Mono.just(List.<EnrolmentEvent>of())
                        : upsertClass(event, classId, now).flatMap(changed -> !changed ? ignoreStaleEvent(event)
                                : classOfferingRepository.lockById(classId)
                                        .flatMap(offering -> afterClassChanged(event.type(), offering, now))))
                .map(events -> TransactionResult.<Void>of(null, events));
        return enrolmentEventPublisher.publishAfterCommit(work).then();
    }

    private Mono<List<EnrolmentEvent>> afterClassChanged(ClassEvent.Type type, ClassOffering offering, Instant now) {
        return switch (type) {
            case CANCELLED -> cancelEveryone(offering, now);
            case COMPLETED -> waitlistRepository.closeAll(offering.getId()).thenReturn(List.of());
            // More seats or a later start can open places for waitlisted students.
            case PUBLISHED, UPDATED -> seatService.notifyWaitlist(offering, now);
        };
    }

    /** The teacher cancelled: cancel every seat (paid ones are refunded), free the seats, close the waitlist. */
    private Mono<List<EnrolmentEvent>> cancelEveryone(ClassOffering offering, Instant now) {
        return enrolmentRepository.lockAllActive(offering.getId())
                .concatMap(enrolment -> {
                    boolean paid = enrolment.getStatus() == EnrolmentStatus.CONFIRMED;
                    EnrolmentStatusChanges.cancel(enrolment, CancelledBy.TEACHER, paid, now);
                    return enrolmentRepository.save(enrolment);
                })
                .map(saved -> EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.CANCELLED, saved, now))
                .collectList()
                .flatMap(events -> classOfferingRepository.clearSeats(offering.getId())
                        .then(waitlistRepository.closeAll(offering.getId()))
                        .doOnSuccess(rows -> log.info("Class {} cancelled by the teacher: {} enrolments cancelled",
                                offering.getId(), events.size()))
                        .thenReturn(events));
    }

    private Mono<List<EnrolmentEvent>> ignoreStaleEvent(ClassEvent event) {
        log.debug("Ignored class event {} (version {} is not newer)", event.eventId(), event.version());
        return Mono.just(List.of());
    }

    /** True when the row was inserted or updated (false: we already have a newer version). */
    private Mono<Boolean> upsertClass(ClassEvent event, UUID classId, Instant now) {
        GenericExecuteSpec statement = databaseClient.sql(UPSERT_CLASS)
                .bind("id", classId)
                .bind("version", event.version())
                .bind("teacherId", UUID.fromString(event.teacherId()))
                .bind("teacherName", event.teacherName())
                .bind("title", event.title())
                .bind("subject", event.subject())
                .bind("language", event.language() == null ? "en" : event.language())
                .bind("startsAt", event.startsAt())
                .bind("durationMinutes", event.durationMinutes())
                .bind("maxSeats", event.maxSeats())
                .bind("priceMinor", event.priceMinor())
                .bind("currency", event.currency())
                .bind("refundCutoffHours", event.refundCutoffHours())
                .bind("clipsAllowed", event.clipsAllowed())
                .bind("status", statusOf(event.type()).name())
                .bind("updatedAt", now);
        statement = bindNullable(statement, "description", event.description());
        statement = bindNullable(statement, "grade", event.grade());
        return statement.fetch().rowsUpdated().map(rows -> rows > 0);
    }

    private static GenericExecuteSpec bindNullable(GenericExecuteSpec statement, String name, String value) {
        return value == null ? statement.bindNull(name, String.class) : statement.bind(name, value);
    }

    private static ClassStatus statusOf(ClassEvent.Type type) {
        return switch (type) {
            case PUBLISHED, UPDATED -> ClassStatus.PUBLISHED;
            case CANCELLED -> ClassStatus.CANCELLED;
            case COMPLETED -> ClassStatus.COMPLETED;
        };
    }

    /** A broken event can never succeed, so it is rejected (and skipped) instead of retried. */
    private static void validate(ClassEvent event) {
        if (event.type() == null || event.classId() == null || event.teacherId() == null
                || event.teacherName() == null || event.title() == null || event.subject() == null
                || event.startsAt() == null || event.currency() == null || event.durationMinutes() <= 0
                || event.maxSeats() <= 0 || event.priceMinor() < 0) {
            throw new IllegalArgumentException("Incomplete class event " + event.eventId());
        }
    }
}
