package org.example.studentservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** The Notifications table in Account settings. Stored as JSON in students.notification_prefs. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationPreferencesDto {

    @NotNull
    @Valid
    private NotificationChannelsDto classReminders;

    @NotNull
    @Valid
    private NotificationChannelsDto newNotes;

    @NotNull
    @Valid
    private NotificationChannelsDto classQuestions;

    @NotNull
    @Valid
    private NotificationChannelsDto paymentReceipts;

    @NotNull
    @Valid
    private NotificationChannelsDto offersAndNews;
}
