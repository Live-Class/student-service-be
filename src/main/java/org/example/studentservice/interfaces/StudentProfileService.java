package org.example.studentservice.interfaces;

import org.example.studentservice.dto.NotificationPreferencesDto;
import org.example.studentservice.dto.ProfileResponseDto;
import org.example.studentservice.dto.UpdateProfileRequestDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import reactor.core.publisher.Mono;

/** The signed-in student's profile and Account settings. The profile is created on first use. */
@Tag(name = "My profile")
@RestController
@RequestMapping("/api/students/me")
public interface StudentProfileService {

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get my profile")
    @GetMapping
    Mono<ProfileResponseDto> getMyProfile();

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Update my profile; fields left out keep their value")
    @PatchMapping
    Mono<ProfileResponseDto> updateMyProfile(@Valid @RequestBody UpdateProfileRequestDto updateProfileRequestDto);

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Get my notification settings (email / SMS / push per topic)")
    @GetMapping("/notification-preferences")
    Mono<NotificationPreferencesDto> getMyNotificationPreferences();

    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Replace my notification settings")
    @PutMapping("/notification-preferences")
    Mono<NotificationPreferencesDto> updateMyNotificationPreferences(
            @Valid @RequestBody NotificationPreferencesDto notificationPreferencesDto);
}
