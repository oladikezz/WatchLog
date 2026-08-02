package dev.aurion.watchlog.notify;

import org.bukkit.Location;

import java.time.Instant;
import java.util.UUID;

public record WatchEvent(
        UUID playerUuid,
        String playerName,
        String action,
        String details,
        Location location,
        Instant occurredAt
) {
    public static WatchEvent inventory(UUID uuid, String playerName, String item, int amount) {
        return new WatchEvent(
                uuid,
                playerName,
                "SUSPICIOUS_ITEM",
                "подозрительный предмет: " + item + " x" + amount,
                null,
                Instant.now()
        );
    }

    public static WatchEvent container(
            UUID uuid, String playerName, String item, int amount, String owner, Location location
    ) {
        return new WatchEvent(
                uuid,
                playerName,
                "FOREIGN_CONTAINER_TAKE",
                "взял " + item + " x" + amount + " из чужого хранилища (владелец: " + owner + ")",
                location.clone(),
                Instant.now()
        );
    }

    public String chatText() {
        if (location == null) {
            return "[Watchlog] У игрока " + playerName + " появился " + details;
        }
        return "[Watchlog] Игрок " + playerName + " " + details + ", координаты: "
                + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ()
                + " (" + location.getWorld().getName() + ")";
    }
}
