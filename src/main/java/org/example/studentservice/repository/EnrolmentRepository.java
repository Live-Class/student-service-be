package org.example.studentservice.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

import org.example.studentservice.enums.EnrolmentStatus;
import org.example.studentservice.models.Enrolment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface EnrolmentRepository extends R2dbcRepository<Enrolment, UUID> {

    String ACTIVE = "('PENDING_PAYMENT', 'CONFIRMED')";

    /** End of the class, in SQL. */
    String ENDS_AT = "(c.starts_at + make_interval(mins => c.duration_minutes))";

    Mono<Enrolment> findByIdAndStudentId(UUID id, UUID studentId);

    /** The student's latest enrolment for the class, in any status. */
    Mono<Enrolment> findFirstByClassIdAndStudentIdOrderByCreatedAtDesc(UUID classId, UUID studentId);

    Flux<Enrolment> findAllByStudentIdAndClassIdInAndStatusIn(UUID studentId, Collection<UUID> classIds,
            Collection<EnrolmentStatus> statuses);

    /** "My classes > Cancelled", latest first (sort comes from the Pageable). */
    Flux<Enrolment> findAllByStudentIdAndStatus(UUID studentId, EnrolmentStatus status, Pageable pageable);

    Mono<Long> countByStudentIdAndStatus(UUID studentId, EnrolmentStatus status);

    // Row locks: only work inside a transaction, and only after the class row is locked.

    @Query("SELECT * FROM enrolments WHERE id = :id FOR UPDATE")
    Mono<Enrolment> lockById(UUID id);

    @Query("SELECT * FROM enrolments WHERE class_id = :classId AND student_id = :studentId AND status IN " + ACTIVE
            + " FOR UPDATE")
    Mono<Enrolment> lockActive(UUID classId, UUID studentId);

    @Query("SELECT * FROM enrolments WHERE class_id = :classId AND status IN " + ACTIVE + " FOR UPDATE")
    Flux<Enrolment> lockAllActive(UUID classId);

    // Bulk updates: one statement instead of loading and saving every row.

    /** Releases this class's seat holds that ran out (the class row must be locked). */
    @Query("UPDATE enrolments SET status = 'EXPIRED', hold_expires_at = NULL, updated_at = :now "
            + "WHERE class_id = :classId AND status = 'PENDING_PAYMENT' AND hold_expires_at <= :now RETURNING *")
    Flux<Enrolment> expireHolds(UUID classId, Instant now);

    @Query("SELECT DISTINCT class_id FROM enrolments WHERE status = 'PENDING_PAYMENT' AND hold_expires_at <= :now "
            + "LIMIT 200")
    Flux<UUID> classesWithExpiredHolds(Instant now);

    @Modifying
    @Query("UPDATE enrolments SET attended_at = COALESCE(attended_at, :at), updated_at = :at "
            + "WHERE class_id = :classId AND student_id = :studentId AND status = 'CONFIRMED'")
    Mono<Integer> markAttended(UUID classId, UUID studentId, Instant at);

    // "My classes" upcoming/past: these need the class's start and end time, so they join class_offerings.

    /** Seats held or confirmed for classes that haven't ended yet, soonest first. */
    @Query("SELECT e.* FROM enrolments e JOIN class_offerings c ON c.id = e.class_id "
            + "WHERE e.student_id = :studentId AND e.status IN " + ACTIVE + " AND c.status = 'PUBLISHED' "
            + "AND " + ENDS_AT + " > :now ORDER BY c.starts_at LIMIT :limit OFFSET :offset")
    Flux<Enrolment> findUpcoming(UUID studentId, Instant now, int limit, long offset);

    @Query("SELECT COUNT(*) FROM enrolments e JOIN class_offerings c ON c.id = e.class_id "
            + "WHERE e.student_id = :studentId AND e.status IN " + ACTIVE + " AND c.status = 'PUBLISHED' "
            + "AND " + ENDS_AT + " > :now")
    Mono<Long> countUpcoming(UUID studentId, Instant now);

    /** Confirmed classes that have ended, latest first. */
    @Query("SELECT e.* FROM enrolments e JOIN class_offerings c ON c.id = e.class_id "
            + "WHERE e.student_id = :studentId AND e.status = 'CONFIRMED' "
            + "AND (c.status = 'COMPLETED' OR " + ENDS_AT + " <= :now) "
            + "ORDER BY c.starts_at DESC LIMIT :limit OFFSET :offset")
    Flux<Enrolment> findPast(UUID studentId, Instant now, int limit, long offset);

    @Query("SELECT COUNT(*) FROM enrolments e JOIN class_offerings c ON c.id = e.class_id "
            + "WHERE e.student_id = :studentId AND e.status = 'CONFIRMED' "
            + "AND (c.status = 'COMPLETED' OR " + ENDS_AT + " <= :now)")
    Mono<Long> countPast(UUID studentId, Instant now);
}
