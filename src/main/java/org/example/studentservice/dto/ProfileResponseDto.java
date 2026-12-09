package org.example.studentservice.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** GET /api/students/me. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileResponseDto {

    private UUID userId;

    private String email;

    private String displayName;

    private String grade;

    private String country;

    private String language;

    private String timeZone;

    private String currency;

    private boolean showNameInChat;

    private Instant createdAt;

    private Instant updatedAt;
}
