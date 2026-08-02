package dev.aurion.watchlog.model;

import java.time.Instant;
import java.util.UUID;

public record WatchEntry(
        UUID uuid,
        String lastName,
        UUID addedByUuid,
        String addedByName,
        Instant addedAt,
        String reason
) {
}
