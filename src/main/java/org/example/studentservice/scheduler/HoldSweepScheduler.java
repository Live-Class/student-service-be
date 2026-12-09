package org.example.studentservice.scheduler;

import org.example.studentservice.service.EnrolmentServiceImpl;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Every app.student.hold-sweep-interval, releases seat holds whose 10 minutes ran out, so the seats show as free
 * and waitlisted students are told. (Enrolling also releases a class's expired holds first.) Safe with several
 * instances: each class is handled under its row lock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HoldSweepScheduler {

    private final EnrolmentServiceImpl enrolmentService;

    /**
     * Spring calls this method once and then subscribes to the returned Mono on every run. Mono.defer makes each
     * run start fresh (new "now"), otherwise every run would reuse the time of the first one.
     */
    @Scheduled(initialDelayString = "${app.student.hold-sweep-interval:30s}",
            fixedDelayString = "${app.student.hold-sweep-interval:30s}")
    public Mono<Void> releaseExpiredHolds() {
        return Mono.defer(enrolmentService::releaseExpiredHolds)
                .doOnNext(released -> {
                    if (released > 0) {
                        log.info("Released {} expired seat holds", released);
                    }
                })
                .onErrorResume(ex -> {
                    log.warn("Seat hold sweep failed: {}", ex.toString());
                    return Mono.empty();
                })
                .then();
    }
}
