package org.example.studentservice.models;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The student's own settings. The id is the user id from the JWT. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "students")
public class StudentProfile {

    @Id
    private UUID userId;

    private String displayName;

    private String grade;

    private String country;

    private String language;

    private String timeZone;

    private String currency;

    private boolean showNameInChat;

    /** JSON of NotificationPreferencesDto; null means the defaults. */
    private String notificationPrefs;

    private Instant createdAt;

    private Instant updatedAt;
}
