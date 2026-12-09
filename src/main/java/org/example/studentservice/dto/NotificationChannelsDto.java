package org.example.studentservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One row of the Notifications settings table: a switch per channel. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationChannelsDto {

    private boolean email;

    private boolean sms;

    private boolean push;
}
