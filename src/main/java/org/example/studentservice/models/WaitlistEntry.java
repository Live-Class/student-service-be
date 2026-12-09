package org.example.studentservice.models;

import java.time.Instant;
import java.util.UUID;

import org.example.studentservice.enums.WaitlistStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A student's place in the queue of a full class. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "waitlist_entries")
public class WaitlistEntry {

    @Id
    private UUID id;

    private UUID classId;

    private UUID studentId;

    private WaitlistStatus status;

    private Instant createdAt;

    private Instant notifiedAt;
}
