package org.example.studentservice.publisher;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.models.Enrolment;
import org.example.studentservice.models.WaitlistEntry;
import org.example.studentservice.util.TransactionResult;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;

import com.live_class_backend.commons.events.EnrolmentEvent;
import com.live_class_backend.commons.events.EventTopics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes {@link EnrolmentEvent}s on {@code enrolment.events}, always after the database change is committed.
 * The key is the enrolment id (the class id for waitlist events), so events of one enrolment stay in order.
 *
 * <p>Best effort: if Kafka is down the change is kept and the failure is logged. Move to a transactional outbox
 * table once payment-service relies on these events for refunds.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EnrolmentEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;

    private final JsonMapper jsonMapper;

    private final TransactionalOperator transactionalOperator;

    /** Runs the work in one database transaction, then publishes the events it produced. */
    public <T> Mono<T> publishAfterCommit(Mono<TransactionResult<T>> work) {
        return transactionalOperator.transactional(work)
                .flatMap(result -> publish(result.getEvents()).then(Mono.justOrEmpty(result.getValue())));
    }

    public Mono<Void> publish(List<EnrolmentEvent> events) {
        return Flux.fromIterable(events).concatMap(this::publishOne).then();
    }

    private Mono<Void> publishOne(EnrolmentEvent event) {
        String key = event.enrolmentId() != null ? event.enrolmentId() : event.classId();
        // KafkaTemplate.send can block while fetching metadata, so keep it off the web threads.
        return Mono.fromCallable(() -> jsonMapper.writeValueAsString(event))
                .flatMap(json -> Mono.fromFuture(() -> kafkaTemplate.send(EventTopics.ENROLMENT_EVENTS, key, json)))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnSuccess(sent -> log.debug("Published {} for enrolment {} (class {})", event.type(),
                        event.enrolmentId(), event.classId()))
                .onErrorResume(ex -> {
                    log.error("Could not publish {} for enrolment {} (class {}): {}", event.type(),
                            event.enrolmentId(), event.classId(), ex.toString());
                    return Mono.empty();
                })
                .then();
    }

    /** An event about one enrolment (SEAT_HELD, CONFIRMED, CANCELLED, HOLD_EXPIRED). */
    public static EnrolmentEvent enrolmentEvent(EnrolmentEvent.Type type, Enrolment enrolment, Instant now) {
        return new EnrolmentEvent(UUID.randomUUID().toString(), type, enrolment.getId().toString(),
                enrolment.getClassId().toString(), enrolment.getStudentId().toString(), enrolment.getAmountMinor(),
                enrolment.getCurrency(), enrolment.getPaymentId(),
                enrolment.getCancelledBy() == null ? null : enrolment.getCancelledBy().name(),
                enrolment.isRefundDue(), now);
    }

    /** "A seat is free" for a waitlisted student (notification-service tells them). */
    public static EnrolmentEvent seatAvailableEvent(WaitlistEntry entry, ClassOffering offering, Instant now) {
        return new EnrolmentEvent(UUID.randomUUID().toString(), EnrolmentEvent.Type.WAITLIST_SEAT_AVAILABLE, null,
                entry.getClassId().toString(), entry.getStudentId().toString(), offering.getPriceMinor(),
                offering.getCurrency(), null, null, false, now);
    }
}
