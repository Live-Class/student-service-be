package org.example.studentservice.service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.UUID;

import org.example.studentservice.dto.NotificationChannelsDto;
import org.example.studentservice.dto.NotificationPreferencesDto;
import org.example.studentservice.dto.ProfileResponseDto;
import org.example.studentservice.dto.UpdateProfileRequestDto;
import org.example.studentservice.interfaces.StudentProfileService;
import org.example.studentservice.mapper.StudentProfileMapper;
import org.example.studentservice.models.StudentProfile;
import org.example.studentservice.repository.StudentProfileRepository;
import org.example.studentservice.util.CurrentStudent;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.live_class_backend.commons.exception.ExceptionUtils;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/** The student's own settings. A profile is created the first time a student uses the service. */
@Service
@RequiredArgsConstructor
public class StudentProfileServiceImpl implements StudentProfileService {

    private final StudentProfileRepository studentProfileRepository;

    private final R2dbcEntityTemplate r2dbcEntityTemplate;

    private final StudentProfileMapper studentProfileMapper;

    private final JsonMapper jsonMapper;

    private final Clock clock;

    @Override
    public Mono<ProfileResponseDto> getMyProfile() {
        return CurrentStudent.user().flatMap(user -> getOrCreateProfile(CurrentStudent.idOf(user))
                .map(profile -> studentProfileMapper.studentProfileToProfileResponseDto(profile, user.email())));
    }

    @Override
    public Mono<ProfileResponseDto> updateMyProfile(UpdateProfileRequestDto request) {
        if (request.getTimeZone() != null && !isKnownTimeZone(request.getTimeZone())) {
            return ExceptionUtils.withLocalizedError(HttpStatus.BAD_REQUEST, "student.time.zone.invalid",
                    request.getTimeZone());
        }
        return CurrentStudent.user().flatMap(user -> getOrCreateProfile(CurrentStudent.idOf(user))
                .flatMap(profile -> {
                    if (request.getDisplayName() != null) {
                        profile.setDisplayName(blankToNull(request.getDisplayName()));
                    }
                    if (request.getGrade() != null) {
                        profile.setGrade(blankToNull(request.getGrade()));
                    }
                    if (request.getCountry() != null) {
                        profile.setCountry(request.getCountry().toUpperCase());
                    }
                    if (request.getLanguage() != null) {
                        profile.setLanguage(request.getLanguage());
                    }
                    if (request.getTimeZone() != null) {
                        profile.setTimeZone(request.getTimeZone());
                    }
                    if (request.getCurrency() != null) {
                        profile.setCurrency(request.getCurrency().toUpperCase());
                    }
                    if (request.getShowNameInChat() != null) {
                        profile.setShowNameInChat(request.getShowNameInChat());
                    }
                    profile.setUpdatedAt(clock.instant());
                    return studentProfileRepository.save(profile);
                })
                .map(profile -> studentProfileMapper.studentProfileToProfileResponseDto(profile, user.email())));
    }

    @Override
    public Mono<NotificationPreferencesDto> getMyNotificationPreferences() {
        return CurrentStudent.id().flatMap(this::getOrCreateProfile).map(this::readPreferences);
    }

    @Override
    public Mono<NotificationPreferencesDto> updateMyNotificationPreferences(NotificationPreferencesDto preferences) {
        return CurrentStudent.id().flatMap(this::getOrCreateProfile)
                .flatMap(profile -> {
                    profile.setNotificationPrefs(jsonMapper.writeValueAsString(preferences));
                    profile.setUpdatedAt(clock.instant());
                    return studentProfileRepository.save(profile);
                })
                .map(this::readPreferences);
    }

    public Mono<StudentProfile> findProfile(UUID userId) {
        return studentProfileRepository.findById(userId);
    }

    /** The id comes from the token, so new profiles are inserted with insert() (save() would try an update). */
    public Mono<StudentProfile> getOrCreateProfile(UUID userId) {
        return studentProfileRepository.findById(userId)
                .switchIfEmpty(Mono.defer(() -> r2dbcEntityTemplate.insert(newProfile(userId))))
                // Two first requests at the same time: the other one created it.
                .onErrorResume(DuplicateKeyException.class, ex -> studentProfileRepository.findById(userId));
    }

    private StudentProfile newProfile(UUID userId) {
        return StudentProfile.builder()
                .userId(userId)
                .language("en")
                .timeZone("UTC")
                .showNameInChat(true)
                .createdAt(clock.instant())
                .updatedAt(clock.instant())
                .build();
    }

    private NotificationPreferencesDto readPreferences(StudentProfile profile) {
        if (profile.getNotificationPrefs() == null) {
            return defaultPreferences();
        }
        return jsonMapper.readValue(profile.getNotificationPrefs(), NotificationPreferencesDto.class);
    }

    /** Everything useful on, marketing off. */
    private static NotificationPreferencesDto defaultPreferences() {
        return NotificationPreferencesDto.builder()
                .classReminders(new NotificationChannelsDto(true, true, true))
                .newNotes(new NotificationChannelsDto(true, false, true))
                .classQuestions(new NotificationChannelsDto(false, false, true))
                .paymentReceipts(new NotificationChannelsDto(true, false, false))
                .offersAndNews(new NotificationChannelsDto(false, false, false))
                .build();
    }

    private static boolean isKnownTimeZone(String timeZone) {
        try {
            ZoneId.of(timeZone);
            return true;
        }
        catch (DateTimeException ex) {
            return false;
        }
    }

    private static String blankToNull(String value) {
        return value.isBlank() ? null : value.trim();
    }
}
