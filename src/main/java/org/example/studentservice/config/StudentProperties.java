package org.example.studentservice.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/** app.student.* in application.yml. */
@Data
@ConfigurationProperties("app.student")
public class StudentProperties {

    /** How long a seat is held while the student pays. */
    private Duration seatHold = Duration.ofMinutes(10);

    /** The Join button opens this long before the class starts. */
    private Duration joinOpensBefore = Duration.ofMinutes(5);

    /** Availability is FEW_LEFT when this many seats or fewer are open. */
    private int fewSeatsLeft = 5;

    /** How often expired seat holds are released (used by HoldSweepScheduler). */
    private Duration holdSweepInterval = Duration.ofSeconds(30);

    /** Dev-only routes under /api/students/dev. Never true in production. */
    private boolean devToolsEnabled = false;
}
