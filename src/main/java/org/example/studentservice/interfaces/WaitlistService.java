package org.example.studentservice.interfaces;

import java.util.List;
import java.util.UUID;

import org.example.studentservice.dto.JoinWaitlistRequestDto;
import org.example.studentservice.dto.WaitlistResponseDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
 * "Full, join waitlist". When a seat becomes free the first waiting student is told and can enrol as usual;
 * seats are not reserved for them.
 */
@Tag(name = "My waitlist")
@RestController
@RequestMapping("/api/students/me/waitlist")
public interface WaitlistService {

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Join the waitlist of a full class")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Mono<WaitlistResponseDto> joinWaitlist(@Valid @RequestBody JoinWaitlistRequestDto joinWaitlistRequestDto);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "The waitlists I'm on, with my place in each queue")
    @GetMapping
    Mono<List<WaitlistResponseDto>> getMyWaitlist();

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Leave a class's waitlist")
    @DeleteMapping("/{classId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    Mono<Void> leaveWaitlist(@PathVariable UUID classId);
}
