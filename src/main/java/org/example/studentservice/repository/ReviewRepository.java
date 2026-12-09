package org.example.studentservice.repository;

import java.util.UUID;

import org.example.studentservice.models.Review;
import org.springframework.data.domain.Pageable;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ReviewRepository extends R2dbcRepository<Review, UUID> {

    Mono<Boolean> existsByEnrolmentId(UUID enrolmentId);

    Flux<Review> findAllByTeacherId(UUID teacherId, Pageable pageable);

    Mono<Long> countByTeacherId(UUID teacherId);
}
