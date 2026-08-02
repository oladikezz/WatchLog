package dev.aurion.watchlog.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

public record WatchlogConfig(
        boolean inventoryEnabled,
        boolean containersEnabled,
        long inventoryIntervalTicks,
        Map<Material, Integer> inventoryThresholds,
        OwnerStrategy ownerStrategy,
        int coreProtectLookbackSeconds,
        UnknownOwnerPolicy unknownOwnerPolicy,
        boolean chatEnabled,
        long cooldownMillis,
        boolean discordEnabled,
        String webhookUrl,
        String webhookUsername,
        String logFile
) {
    public enum OwnerStrategy { LAST_DEPOSITOR, ORIGINAL_PLACER }
    public enum UnknownOwnerPolicy { SKIP, TREAT_AS_FOREIGN }

    public static WatchlogConfig load(FileConfiguration config, Logger logger) {
        Map<Material, Integer> thresholds = new EnumMap<>(Material.class);
        for (String name : config.getStringList("inventory.trigger-items")) {
            putMaterial(thresholds, name, 1, logger);
        }
        ConfigurationSection quantities = config.getConfigurationSection("inventory.quantity-thresholds");
        if (quantities != null) {
            for (String name : quantities.getKeys(false)) {
                putMaterial(thresholds, name, Math.max(1, quantities.getInt(name)), logger);
            }
        }
        OwnerStrategy strategy = parseEnum(
                OwnerStrategy.class, config.getString("containers.owner-strategy"), OwnerStrategy.LAST_DEPOSITOR, logger);
        UnknownOwnerPolicy policy = parseEnum(
                UnknownOwnerPolicy.class, config.getString("containers.unknown-owner-policy"), UnknownOwnerPolicy.SKIP, logger);
        int interval = Math.max(1, config.getInt("inventory.check-interval-seconds", 5));
        long lookbackDays = Math.max(1, config.getLong("containers.coreprotect-lookback-days", 90));
        int lookbackSeconds = (int) Math.min(Integer.MAX_VALUE, lookbackDays * 86400L);
        return new WatchlogConfig(
                config.getBoolean("modules.inventory", true),
                config.getBoolean("modules.containers", true),
                interval * 20L,
                Collections.unmodifiableMap(new HashMap<>(thresholds)),
                strategy,
                lookbackSeconds,
                policy,
                config.getBoolean("notifications.chat", true),
                Math.max(0, config.getLong("notifications.cooldown-seconds", 12)) * 1000L,
                config.getBoolean("notifications.discord.enabled", false),
                config.getString("notifications.discord.webhook-url", "").trim(),
                config.getString("notifications.discord.username", "Watchlog"),
                config.getString("logging.file", "watchlog-events.log")
        );
    }

    private static void putMaterial(Map<Material, Integer> target, String name, int threshold, Logger logger) {
        Material material = Material.matchMaterial(name);
        if (material == null || material.isAir()) {
            logger.warning("Неизвестный Material в config.yml: " + name);
            return;
        }
        target.put(material, threshold);
    }

    private static <E extends Enum<E>> E parseEnum(
            Class<E> type, String raw, E fallback, Logger logger
    ) {
        try {
            return raw == null ? fallback : Enum.valueOf(type, raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            logger.warning("Некорректное значение " + raw + ", используется " + fallback);
            return fallback;
        }
    }
}
