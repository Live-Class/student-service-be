package org.example.studentservice.interfaces;

import java.util.UUID;

import org.example.studentservice.dto.ClassDetailResponseDto;
import org.example.studentservice.dto.DevClassRequestDto;
import org.example.studentservice.dto.DevPaymentRequestDto;
import org.example.studentservice.dto.EnrolmentResponseDto;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

/**
 * Stand-ins for services that aren't built yet, so the UI team can try every screen. Each route runs the same
 * code as the real Kafka event. Only with STUDENT_DEV_TOOLS=true; otherwise every route answers 404.
 */
@Tag(name = "Dev tools (STUDENT_DEV_TOOLS=true only)")
@RestController
@RequestMapping("/api/students/dev")
public interface DevToolsService {

    @Operation(summary = "Act as teacher-service: publish a class (no id) or replace one (with id)")
    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    Mono<ClassDetailResponseDto> publishClass(@Valid @RequestBody DevClassRequestDto devClassRequestDto);

    @Operation(summary = "Act as teacher-service: the teacher cancels the class (everyone is refunded)")
    @PostMapping("/classes/{classId}/cancel")
    Mono<ClassDetailResponseDto> cancelClass(@PathVariable UUID classId);

    @Operation(summary = "Act as teacher-service: the class is over")
    @PostMapping("/classes/{classId}/complete")
    Mono<ClassDetailResponseDto> completeClass(@PathVariable UUID classId);

    @Operation(summary = "Act as payment-service: succeeded=true confirms the seat hold, false releases it")
    @PostMapping("/enrolments/{enrolmentId}/payment")
    Mono<EnrolmentResponseDto> reportPayment(@PathVariable UUID enrolmentId,
            @Valid @RequestBody DevPaymentRequestDto devPaymentRequestDto);

    @Operation(summary = "Act as streaming-service: record that I joined the class")
    @PostMapping("/classes/{classId}/attendance")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    Mono<Void> recordAttendance(@PathVariable UUID classId);
}
