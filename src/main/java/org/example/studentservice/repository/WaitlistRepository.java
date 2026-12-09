package org.example.studentservice.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

import org.example.studentservice.enums.WaitlistStatus;
import org.example.studentservice.models.WaitlistEntry;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface WaitlistRepository extends R2dbcRepository<WaitlistEntry, UUID> {

    String ACTIVE = "('WAITING', 'NOTIFIED')";

    Mono<WaitlistEntry> findFirstByClassIdAndStudentIdAndStatusIn(UUID classId, UUID studentId,
            Collection<WaitlistStatus> statuses);

    Flux<WaitlistEntry> findAllByStudentIdAndStatusInOrderByCreatedAtAsc(UUID studentId,
            Collection<WaitlistStatus> statuses);

    /** Place in the queue (1-based) = active entries that joined at or before this one. */
    Mono<Long> countByClassIdAndStatusInAndCreatedAtLessThanEqual(UUID classId, Collection<WaitlistStatus> statuses,
            Instant createdAt);

    Mono<Long> countByClassIdAndStatus(UUID classId, WaitlistStatus status);

    /** Place of this entry in its class's queue (1 = next in line). */
    default Mono<Long> positionOf(WaitlistEntry entry) {
        return countByClassIdAndStatusInAndCreatedAtLessThanEqual(entry.getClassId(), WaitlistStatus.ACTIVE,
                entry.getCreatedAt());
    }

    // Bulk updates: one statement instead of loading and saving every row.

    /** Marks the next {@code count} waiting students as notified and returns them (the class row must be locked). */
    @Query("UPDATE waitlist_entries SET status = 'NOTIFIED', notified_at = :now WHERE id IN ("
            + "SELECT id FROM waitlist_entries WHERE class_id = :classId AND status = 'WAITING' "
            + "ORDER BY created_at LIMIT :count) RETURNING *")
    Flux<WaitlistEntry> notifyNext(UUID classId, int count, Instant now);

    @Modifying
    @Query("UPDATE waitlist_entries SET status = 'ENROLLED' WHERE class_id = :classId AND student_id = :studentId "
            + "AND status IN " + ACTIVE)
    Mono<Integer> markEnrolled(UUID classId, UUID studentId);

    @Modifying
    @Query("UPDATE waitlist_entries SET status = 'LEFT' WHERE class_id = :classId AND student_id = :studentId "
            + "AND status IN " + ACTIVE)
    Mono<Integer> leave(UUID classId, UUID studentId);

    @Modifying
    @Query("UPDATE waitlist_entries SET status = 'CLOSED' WHERE class_id = :classId AND status IN " + ACTIVE)
    Mono<Integer> closeAll(UUID classId);
}
