package dev.aurion.watchlog.notify;

import dev.aurion.watchlog.config.WatchlogConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class NotificationService {
    private final JavaPlugin plugin;
    private final WatchlogConfig config;
    private final AuditLog auditLog;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final Map<UUID, Long> lastSent = new HashMap<>();
    private final Map<UUID, List<WatchEvent>> pending = new HashMap<>();
    private final Map<UUID, Integer> scheduledTasks = new HashMap<>();

    public NotificationService(JavaPlugin plugin, WatchlogConfig config, AuditLog auditLog) {
        this.plugin = plugin;
        this.config = config;
        this.auditLog = auditLog;
    }

    public void publish(WatchEvent event) {
        auditLog.write(event);
        long now = System.currentTimeMillis();
        long eligibleAt = lastSent.getOrDefault(event.playerUuid(), 0L) + config.cooldownMillis();
        if (now >= eligibleAt) {
            send(List.of(event));
            lastSent.put(event.playerUuid(), now);
            return;
        }
        pending.computeIfAbsent(event.playerUuid(), ignored -> new ArrayList<>()).add(event);
        if (!scheduledTasks.containsKey(event.playerUuid())) {
            long delayTicks = Math.max(1L, (eligibleAt - now + 49L) / 50L);
            int taskId = Bukkit.getScheduler().scheduleSyncDelayedTask(
                    plugin, () -> flush(event.playerUuid()), delayTicks);
            scheduledTasks.put(event.playerUuid(), taskId);
        }
    }

    private void flush(UUID playerUuid) {
        scheduledTasks.remove(playerUuid);
        List<WatchEvent> events = pending.remove(playerUuid);
        if (events == null || events.isEmpty()) {
            return;
        }
        send(events);
        lastSent.put(playerUuid, System.currentTimeMillis());
    }

    private void send(List<WatchEvent> events) {
        String message;
        if (events.size() == 1) {
            message = events.getFirst().chatText();
        } else {
            message = events.getFirst().chatText() + " (и ещё событий: " + (events.size() - 1) + ")";
        }
        if (config.chatEnabled()) {
            Component component = Component.text(message, NamedTextColor.GOLD);
            for (Player recipient : Bukkit.getOnlinePlayers()) {
                if (recipient.hasPermission("watchlog.notify")) {
                    recipient.sendMessage(component);
                }
            }
            Bukkit.getConsoleSender().sendMessage(component);
        }
        if (config.discordEnabled() && !config.webhookUrl().isBlank()) {
            sendWebhook(events, message);
        }
    }

    private void sendWebhook(List<WatchEvent> events, String summary) {
        WatchEvent first = events.getFirst();
        String coordinates = first.location() == null ? "" : ","
                + "{\"name\":\"Мир\",\"value\":\"" + escape(first.location().getWorld().getName())
                + "\",\"inline\":true},"
                + "{\"name\":\"Координаты\",\"value\":\""
                + first.location().getBlockX() + " "
                + first.location().getBlockY() + " "
                + first.location().getBlockZ() + "\",\"inline\":true}";
        String payload = "{"
                + "\"username\":\"" + escape(config.webhookUsername()) + "\","
                + "\"content\":\"" + escape(summary) + "\","
                + "\"allowed_mentions\":{\"parse\":[]},"
                + "\"embeds\":[{"
                + "\"title\":\"Watchlog: " + escape(first.action()) + "\","
                + "\"description\":\"" + escape(first.details()) + "\","
                + "\"timestamp\":\"" + first.occurredAt() + "\","
                + "\"footer\":{\"text\":\"UUID: " + first.playerUuid() + "\"},"
                + "\"fields\":["
                + "{\"name\":\"Игрок\",\"value\":\"" + escape(first.playerName()) + "\",\"inline\":true},"
                + "{\"name\":\"Действие\",\"value\":\"" + escape(first.action()) + "\",\"inline\":true}"
                + coordinates
                + "]"
                + "}]"
                + "}";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.webhookUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                    .build();
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .thenAccept(response -> {
                        if (response.statusCode() < 200 || response.statusCode() >= 300) {
                            plugin.getLogger().warning("Discord webhook вернул HTTP " + response.statusCode());
                        }
                    })
                    .exceptionally(exception -> {
                        plugin.getLogger().warning("Ошибка Discord webhook: " + exception.getMessage());
                        return null;
                    });
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Некорректный Discord webhook URL: " + exception.getMessage());
        }
    }

    private static String escape(String value) {
        StringBuilder result = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> {
                    if (c < 0x20) {
                        result.append("\\u%04x".formatted((int) c));
                    } else {
                        result.append(c);
                    }
                }
            }
        }
        return result.toString();
    }

    public void shutdown() {
        for (int taskId : scheduledTasks.values()) {
            Bukkit.getScheduler().cancelTask(taskId);
        }
        scheduledTasks.clear();
        pending.clear();
    }
}
