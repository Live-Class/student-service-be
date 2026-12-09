package org.example.studentservice.util;

import java.util.ArrayList;
import java.util.List;

import com.live_class_backend.commons.events.EnrolmentEvent;

import lombok.Getter;

/**
 * What a database transaction returns: its value plus the Kafka events to publish once it has committed
 * (publishing inside the transaction could announce a change that is then rolled back).
 */
@Getter
public class TransactionResult<T> {

    private final T value;

    private final List<EnrolmentEvent> events;

    private TransactionResult(T value, List<EnrolmentEvent> events) {
        this.value = value;
        this.events = List.copyOf(events);
    }

    public static <T> TransactionResult<T> of(T value, List<EnrolmentEvent> events) {
        return new TransactionResult<>(value, events);
    }

    public static <T> TransactionResult<T> of(T value) {
        return new TransactionResult<>(value, List.of());
    }

    @SafeVarargs
    public static List<EnrolmentEvent> concat(List<EnrolmentEvent>... lists) {
        List<EnrolmentEvent> all = new ArrayList<>();
        for (List<EnrolmentEvent> list : lists) {
            all.addAll(list);
        }
        return all;
    }
}
