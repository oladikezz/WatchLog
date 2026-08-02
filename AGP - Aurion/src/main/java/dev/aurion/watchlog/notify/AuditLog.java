package dev.aurion.watchlog.notify;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class AuditLog {
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ssXXX").withZone(ZoneId.systemDefault());

    private final JavaPlugin plugin;
    private final Path file;

    public AuditLog(JavaPlugin plugin, String fileName) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve(fileName).normalize();
        if (!file.startsWith(plugin.getDataFolder().toPath().normalize())) {
            throw new IllegalArgumentException("logging.file должен находиться в папке плагина");
        }
    }

    public synchronized void write(WatchEvent event) {
        String location = event.location() == null
                ? "-"
                : event.location().getWorld().getName() + ":"
                + event.location().getBlockX() + ","
                + event.location().getBlockY() + ","
                + event.location().getBlockZ();
        String line = "%s | %s | %s (%s) | %s | %s%n".formatted(
                FORMATTER.format(event.occurredAt()),
                event.action(),
                event.playerName(),
                event.playerUuid(),
                location,
                event.details().replace('\n', ' ')
        );
        try {
            Files.writeString(
                    file,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            plugin.getLogger().severe("Не удалось записать audit log: " + exception.getMessage());
        }
    }
}
