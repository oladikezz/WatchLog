package dev.aurion.watchlog.coreprotect;

import dev.aurion.watchlog.config.WatchlogConfig;
import net.coreprotect.CoreProtect;
import net.coreprotect.CoreProtectAPI;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class CoreProtectHook {
    private final JavaPlugin plugin;
    private CoreProtectAPI api;

    public CoreProtectHook(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean hook() {
        Plugin candidate = plugin.getServer().getPluginManager().getPlugin("CoreProtect");
        if (!(candidate instanceof CoreProtect coreProtect) || !candidate.isEnabled()) {
            api = null;
            return false;
        }
        CoreProtectAPI found = coreProtect.getAPI();
        if (found == null || !found.isEnabled() || found.APIVersion() < 6) {
            api = null;
            return false;
        }
        api = found;
        plugin.getLogger().info("CoreProtect API v" + api.APIVersion() + " подключён");
        return true;
    }

    public Optional<String> resolveOwner(Block block, WatchlogConfig config) {
        if (api == null) {
            return Optional.empty();
        }
        try {
            if (config.ownerStrategy() == WatchlogConfig.OwnerStrategy.LAST_DEPOSITOR) {
                Optional<String> depositor = findLastDepositor(block.getLocation(), config.coreProtectLookbackSeconds());
                if (depositor.isPresent()) {
                    return depositor;
                }
            }
            return findLatestPlacer(block, config.coreProtectLookbackSeconds());
        } catch (Exception exception) {
            plugin.getLogger().warning("Ошибка lookup CoreProtect: " + exception.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> findLastDepositor(Location location, int seconds) throws Exception {
        Method lookup;
        try {
            lookup = api.getClass().getMethod("containerLookup", Location.class, int.class);
        } catch (NoSuchMethodException exception) {
            return Optional.empty();
        }
        Object raw = lookup.invoke(api, location, seconds);
        if (!(raw instanceof List<?> results)) {
            return Optional.empty();
        }
        String selected = null;
        long selectedTimestamp = Long.MIN_VALUE;
        for (Object result : results) {
            if (result == null || !isDeposit(result)) {
                continue;
            }
            String player = invokeString(result, "getPlayer", "getUser", "player", "user");
            Long timestamp = invokeLong(result, "getTimestamp", "timestamp", "getTime");
            if (player != null && timestamp != null && timestamp > selectedTimestamp && isPlayerName(player)) {
                selected = player;
                selectedTimestamp = timestamp;
            }
        }
        return Optional.ofNullable(selected);
    }

    private boolean isDeposit(Object result) {
        Object added = invoke(result, "isAdded", "getAdded");
        if (added instanceof Boolean value) {
            return value;
        }
        Object action = invoke(result, "getAction", "getActionId", "action");
        if (action instanceof Number number) {
            return number.intValue() == 1;
        }
        if (action != null) {
            String text = action.toString().toUpperCase(Locale.ROOT);
            return text.contains("ADD") || text.contains("DEPOSIT");
        }
        return false;
    }

    private Optional<String> findLatestPlacer(Block block, int seconds) {
        List<String[]> results = api.blockLookup(block, seconds);
        if (results == null) {
            return Optional.empty();
        }
        String selected = null;
        long selectedTimestamp = Long.MIN_VALUE;
        for (String[] value : results) {
            CoreProtectAPI.ParseResult parsed = api.parseResult(value);
            if (parsed.getActionId() == 1
                    && !parsed.isRolledBack()
                    && parsed.getTimestamp() > selectedTimestamp
                    && isPlayerName(parsed.getPlayer())) {
                selected = parsed.getPlayer();
                selectedTimestamp = parsed.getTimestamp();
            }
        }
        return Optional.ofNullable(selected);
    }

    private static Object invoke(Object target, String... methodNames) {
        for (String name : methodNames) {
            try {
                return target.getClass().getMethod(name).invoke(target);
            } catch (ReflectiveOperationException ignored) {
                // Try the next API spelling.
            }
        }
        return null;
    }

    private static String invokeString(Object target, String... names) {
        Object value = invoke(target, names);
        return value instanceof String string ? string : null;
    }

    private static Long invokeLong(Object target, String... names) {
        Object value = invoke(target, names);
        return value instanceof Number number ? number.longValue() : null;
    }

    private static boolean isPlayerName(String name) {
        return !name.startsWith("#") && !name.isBlank();
    }
}
