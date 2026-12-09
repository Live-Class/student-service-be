package org.example.studentservice.repository;

import java.util.UUID;

import org.example.studentservice.models.ClassOffering;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import reactor.core.publisher.Mono;

/**
 * Lock order everywhere: the class row first, then its enrolments. Taking the class row lock serialises all
 * seat changes of one class, so seats can never be oversold.
 */
@Repository
public interface ClassOfferingRepository extends R2dbcRepository<ClassOffering, UUID> {

    /** Row lock (SELECT ... FOR UPDATE); only works inside a transaction. */
    @Query("SELECT * FROM class_offerings WHERE id = :id FOR UPDATE")
    Mono<ClassOffering> lockById(UUID id);

    /** Atomic +1 / -1 so two requests can never overwrite each other's count. */
    @Modifying
    @Query("UPDATE class_offerings SET seats_taken = GREATEST(seats_taken + :delta, 0) WHERE id = :id")
    Mono<Integer> adjustSeats(UUID id, int delta);

    @Modifying
    @Query("UPDATE class_offerings SET seats_taken = 0 WHERE id = :id")
    Mono<Integer> clearSeats(UUID id);
}
