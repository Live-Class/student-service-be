package org.example.studentservice.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.config.StudentProperties;
import org.example.studentservice.dto.ClassDetailResponseDto;
import org.example.studentservice.dto.DevClassRequestDto;
import org.example.studentservice.dto.DevPaymentRequestDto;
import org.example.studentservice.dto.EnrolmentResponseDto;
import org.example.studentservice.interfaces.DevToolsService;
import org.example.studentservice.models.ClassOffering;
import org.example.studentservice.repository.ClassOfferingRepository;
import org.example.studentservice.util.CurrentStudent;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.events.AttendanceEvent;
import com.live_class_backend.commons.events.ClassEvent;
import com.live_class_backend.commons.events.PaymentEvent;
import com.live_class_backend.commons.exception.ErrorCodes;
import com.live_class_backend.commons.exception.ExceptionUtils;
import com.live_class_backend.commons.security.CurrentUser;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/**
 * Builds the same events teacher-, payment- and streaming-service will send, and runs them through the real
 * handlers. Any signed-in user may call these, but only when app.student.dev-tools-enabled is true.
 */
@Service
@RequiredArgsConstructor
public class DevToolsServiceImpl implements DevToolsService {

    private final StudentProperties studentProperties;

    private final ClassSyncService classSyncService;

    private final EnrolmentServiceImpl enrolmentService;

    private final ClassCatalogServiceImpl classCatalogService;

    private final ClassOfferingRepository classOfferingRepository;

    private final Clock clock;

    @Override
    public Mono<ClassDetailResponseDto> publishClass(DevClassRequestDto request) {
        return checkEnabled().then(CurrentUser.id()).flatMap(callerId -> {
            UUID classId = request.getId() != null ? request.getId() : UUID.randomUUID();
            UUID teacherId = request.getTeacherId() != null ? request.getTeacherId() : UUID.fromString(callerId);
            ClassEvent event = new ClassEvent(UUID.randomUUID().toString(),
                    request.getId() == null ? ClassEvent.Type.PUBLISHED : ClassEvent.Type.UPDATED,
                    classId.toString(), clock.millis(), teacherId.toString(),
                    request.getTeacherName() != null ? request.getTeacherName() : "Dev Teacher",
                    request.getTitle(), request.getDescription(), request.getSubject(), request.getGrade(),
                    request.getLanguage() != null ? request.getLanguage() : "en", request.getStartsAt(),
                    request.getDurationMinutes(), request.getMaxSeats(), request.getPriceMinor(),
                    request.getCurrency() != null ? request.getCurrency() : "INR",
                    request.getRefundCutoffHours() != null ? request.getRefundCutoffHours() : 2,
                    Boolean.TRUE.equals(request.getClipsAllowed()), clock.instant());
            return classSyncService.applyClassEvent(event).then(classCatalogService.getClassDetail(classId, null));
        });
    }

    @Override
    public Mono<ClassDetailResponseDto> cancelClass(UUID classId) {
        return checkEnabled().then(changeClassStatus(classId, ClassEvent.Type.CANCELLED));
    }

    @Override
    public Mono<ClassDetailResponseDto> completeClass(UUID classId) {
        return checkEnabled().then(changeClassStatus(classId, ClassEvent.Type.COMPLETED));
    }

    @Override
    public Mono<EnrolmentResponseDto> reportPayment(UUID enrolmentId, DevPaymentRequestDto request) {
        return checkEnabled().then(CurrentStudent.user()).flatMap(user -> {
            PaymentEvent event = new PaymentEvent(UUID.randomUUID().toString(),
                    request.getSucceeded() ? PaymentEvent.Type.SUCCEEDED : PaymentEvent.Type.FAILED,
                    enrolmentId.toString(), "DEV-" + Long.toString(clock.millis(), 36).toUpperCase(), 0, null,
                    clock.instant());
            return enrolmentService.applyPaymentEvent(event)
                    .then(enrolmentService.getEnrolmentForStudent(CurrentStudent.idOf(user), enrolmentId));
        });
    }

    @Override
    public Mono<Void> recordAttendance(UUID classId) {
        return checkEnabled().then(CurrentStudent.id()).flatMap(studentId -> enrolmentService.applyAttendanceEvent(
                new AttendanceEvent(UUID.randomUUID().toString(), classId.toString(), studentId.toString(),
                        clock.instant())));
    }

    private Mono<ClassDetailResponseDto> changeClassStatus(UUID classId, ClassEvent.Type type) {
        return classOfferingRepository.findById(classId)
                .switchIfEmpty(ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, "student.class.not.found"))
                .flatMap(offering -> classSyncService.applyClassEvent(
                        copyAsEvent(offering, type, clock.millis(), clock.instant())))
                .then(Mono.defer(() -> classCatalogService.getClassDetail(classId, null)));
    }

    private static ClassEvent copyAsEvent(ClassOffering offering, ClassEvent.Type type, long version, Instant now) {
        return new ClassEvent(UUID.randomUUID().toString(), type, offering.getId().toString(),
                Math.max(version, offering.getVersion() + 1), offering.getTeacherId().toString(),
                offering.getTeacherName(), offering.getTitle(), offering.getDescription(), offering.getSubject(),
                offering.getGrade(), offering.getLanguage(), offering.getStartsAt(), offering.getDurationMinutes(),
                offering.getMaxSeats(), offering.getPriceMinor(), offering.getCurrency(),
                offering.getRefundCutoffHours(), offering.isClipsAllowed(), now);
    }

    /** Switched off: answer 404, as if the routes didn't exist. */
    private Mono<Void> checkEnabled() {
        return studentProperties.isDevToolsEnabled() ? Mono.empty()
                : ExceptionUtils.withLocalizedError(HttpStatus.NOT_FOUND, ErrorCodes.NOT_FOUND);
    }
}
