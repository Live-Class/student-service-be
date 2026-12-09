package org.example.studentservice.listener;

import java.time.Duration;

import org.example.studentservice.service.ClassSyncService;
import org.example.studentservice.service.EnrolmentServiceImpl;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.live_class_backend.commons.events.AttendanceEvent;
import com.live_class_backend.commons.events.ClassEvent;
import com.live_class_backend.commons.events.EventTopics;
import com.live_class_backend.commons.events.PaymentEvent;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Events from teacher-, payment- and streaming-service. Each event is handled in one database transaction and
 * recorded in processed_events, so a redelivered event changes nothing. Failures are retried by the error
 * handler in {@code StudentConfiguration}.
 */
@Component
@RequiredArgsConstructor
public class StudentEventListener {

    /** Listener threads are Kafka's own (not the web threads), so waiting for the result is fine here. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final ClassSyncService classSyncService;

    private final EnrolmentServiceImpl enrolmentService;

    private final JsonMapper jsonMapper;

    @KafkaListener(topics = EventTopics.CLASS_EVENTS)
    public void onClassEvent(String json) {
        classSyncService.applyClassEvent(jsonMapper.readValue(json, ClassEvent.class)).block(TIMEOUT);
    }

    @KafkaListener(topics = EventTopics.PAYMENT_EVENTS)
    public void onPaymentEvent(String json) {
        PaymentEvent event = jsonMapper.readValue(json, PaymentEvent.class);
        if (event.type() == null || event.enrolmentId() == null) {
            throw new IllegalArgumentException("Incomplete payment event " + event.eventId());
        }
        enrolmentService.applyPaymentEvent(event).block(TIMEOUT);
    }

    @KafkaListener(topics = EventTopics.ATTENDANCE_EVENTS)
    public void onAttendanceEvent(String json) {
        AttendanceEvent event = jsonMapper.readValue(json, AttendanceEvent.class);
        if (event.classId() == null || event.studentId() == null) {
            throw new IllegalArgumentException("Incomplete attendance event " + event.eventId());
        }
        enrolmentService.applyAttendanceEvent(event).block(TIMEOUT);
    }
}
