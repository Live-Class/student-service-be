package org.example.studentservice.service;

import java.time.Instant;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * Kafka can deliver an event more than once. Call {@link #isFirstTime} inside the same transaction as the
 * event's changes: the id is stored only if the changes are committed too.
 */
@Service
@RequiredArgsConstructor
public class ProcessedEventService {

    private final DatabaseClient databaseClient;

    /** True the first time this event id is seen. */
    public Mono<Boolean> isFirstTime(String eventId, Instant now) {
        if (eventId == null || eventId.isBlank()) {
            return Mono.error(new IllegalArgumentException("Event has no eventId"));
        }
        return databaseClient.sql("INSERT INTO processed_events (event_id, processed_at) VALUES (:id, :at) "
                        + "ON CONFLICT (event_id) DO NOTHING")
                .bind("id", eventId)
                .bind("at", now)
                .fetch()
                .rowsUpdated()
                .map(rows -> rows > 0);
    }
}
