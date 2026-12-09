package org.example.studentservice.interfaces;

import java.util.UUID;

import org.example.studentservice.dto.CancelEnrolmentRequestDto;
import org.example.studentservice.dto.ClassAccessResponseDto;
import org.example.studentservice.dto.EnrolRequestDto;
import org.example.studentservice.dto.EnrolmentResponseDto;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.live_class_backend.commons.pagination.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

/**
 * Enrolling in a class. Enrolling holds a seat for 10 minutes (PENDING_PAYMENT); payment-service then confirms
 * it (CONFIRMED) or the hold runs out (EXPIRED) and the seat goes to the next student.
 */
@Tag(name = "My enrolments")
@RestController
@RequestMapping("/api/students/me")
public interface EnrolmentService {

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Enrol: holds a seat for 10 minutes; pay with the returned enrolment id. Safe to retry")
    @PostMapping("/enrolments")
    @ResponseStatus(HttpStatus.CREATED)
    Mono<EnrolmentResponseDto> createEnrolment(@Valid @RequestBody EnrolRequestDto enrolRequestDto);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "My classes: scope=upcoming (default), past or cancelled")
    @GetMapping("/enrolments")
    Mono<PageResponse<EnrolmentResponseDto>> getMyEnrolments(@RequestParam(defaultValue = "upcoming") String scope,
            Pageable pageable);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get one of my enrolments")
    @GetMapping("/enrolments/{enrolmentId}")
    Mono<EnrolmentResponseDto> getEnrolmentById(@PathVariable UUID enrolmentId);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Cancel a seat hold or an enrolment. After the refund cutoff send acceptNoRefund=true")
    @PostMapping("/enrolments/{enrolmentId}/cancel")
    Mono<EnrolmentResponseDto> cancelEnrolment(@PathVariable UUID enrolmentId,
            @RequestBody(required = false) CancelEnrolmentRequestDto cancelEnrolmentRequestDto);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Waiting room / class-ended page: can I join, review, ...?")
    @GetMapping("/classes/{classId}/access")
    Mono<ClassAccessResponseDto> getClassAccess(@PathVariable UUID classId);
}
