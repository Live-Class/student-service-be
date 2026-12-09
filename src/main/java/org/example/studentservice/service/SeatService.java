package org.example.studentservice.service;

import java.time.Instant;
import java.util.List;

import org.example.studentservice.enums.WaitlistStatus;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.publisher.EnrolmentEventPublisher;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.repository.EnrolmentRepository;
import org.example.studentservice.repository.WaitlistRepository;
import org.example.studentservice.util.EnrolmentRules;
import org.example.studentservice.util.TransactionResult;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.events.EnrolmentEvent;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Seat counting shared by enrolments, payments and class changes. Every method expects the class row to be
 * locked ({@link ClassOfferingRepository#lockById}) in the current transaction, and keeps the in-memory
 * {@code seatsTaken} in step with the database.
 */
@Service
@RequiredArgsConstructor
public class SeatService {

    private final ClassOfferingRepository classOfferingRepository;

    private final EnrolmentRepository enrolmentRepository;

    private final WaitlistRepository waitlistRepository;

    public Mono<Void> takeSeat(ClassOffering offering) {
        offering.setSeatsTaken(offering.getSeatsTaken() + 1);
        return classOfferingRepository.adjustSeats(offering.getId(), 1).then();
    }

    /** Frees seats and tells as many waitlisted students that a seat is available. */
    public Mono<List<EnrolmentEvent>> releaseSeats(ClassOffering offering, int count, Instant now) {
        if (count <= 0) {
            return Mono.just(List.of());
        }
        offering.setSeatsTaken(Math.max(0, offering.getSeatsTaken() - count));
        return classOfferingRepository.adjustSeats(offering.getId(), -count)
                .then(notifyWaitlist(offering, now));
    }

    /** Tells waiting students about open seats: one student per open seat not offered to someone yet. */
    public Mono<List<EnrolmentEvent>> notifyWaitlist(ClassOffering offering, Instant now) {
        if (!EnrolmentRules.openForEnrolment(offering, now) || EnrolmentRules.isFull(offering)) {
            return Mono.just(List.of());
        }
        // Students told earlier who haven't enrolled yet already "have" one of the open seats.
        return waitlistRepository.countByClassIdAndStatus(offering.getId(),
                        WaitlistStatus.NOTIFIED)
                .map(alreadyNotified -> (int) Math.max(0, EnrolmentRules.seatsLeft(offering) - alreadyNotified))
                .flatMapMany(count -> count == 0 ? Flux.empty()
                        : waitlistRepository.notifyNext(offering.getId(), count, now))
                .map(entry -> EnrolmentEventPublisher.seatAvailableEvent(entry, offering, now))
                .collectList();
    }

    /** Expires this class's seat holds that ran out and frees their seats. */
    public Mono<List<EnrolmentEvent>> releaseExpiredHolds(ClassOffering offering, Instant now) {
        return enrolmentRepository.expireHolds(offering.getId(), now)
                .map(expired -> EnrolmentEventPublisher.enrolmentEvent(EnrolmentEvent.Type.HOLD_EXPIRED, expired, now))
                .collectList()
                .flatMap(expiredEvents -> releaseSeats(offering, expiredEvents.size(), now)
                        .map(waitlistEvents -> TransactionResult.concat(expiredEvents, waitlistEvents)));
    }
}
