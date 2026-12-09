package org.example.studentservice.config;

import java.time.Clock;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import com.live_class_backend.commons.events.EventTopics;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;

/** Clock, Kafka topics and the Kafka error handling of student-service. */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StudentProperties.class)
public class StudentConfiguration {

    /** All business rules ask this clock for "now", so tests can move time. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public NewTopic enrolmentEventsTopic() {
        return TopicBuilder.name(EventTopics.ENROLMENT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic classEventsTopic() {
        return TopicBuilder.name(EventTopics.CLASS_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic paymentEventsTopic() {
        return TopicBuilder.name(EventTopics.PAYMENT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic attendanceEventsTopic() {
        return TopicBuilder.name(EventTopics.ATTENDANCE_EVENTS).partitions(3).replicas(1).build();
    }

    /**
     * Temporary failures (database briefly down) are retried 4 times over about 30 seconds. Events that still
     * fail, or can never work (bad JSON, missing fields), are logged and skipped so they don't block the
     * partition. Spring Boot applies this handler to all @KafkaListeners.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOff backOff = new ExponentialBackOff(2_000, 2.0);
        backOff.setMaxAttempts(4);
        DefaultErrorHandler errorHandler = new DefaultErrorHandler((record, ex) -> {
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
            log.error("Skipped event (topic {}, partition {}, offset {}, key {}): {}", record.topic(),
                    record.partition(), record.offset(), record.key(), cause.toString());
        }, backOff);
        errorHandler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class);
        return errorHandler;
    }
}
