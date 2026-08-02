package dev.aurion.watchlog.listener;

import dev.aurion.watchlog.config.WatchlogConfig;
import dev.aurion.watchlog.notify.NotificationService;
import dev.aurion.watchlog.notify.WatchEvent;
import dev.aurion.watchlog.storage.WatchlistRepository;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class InventoryMonitor implements Listener {
    private final JavaPlugin plugin;
    private final WatchlistRepository repository;
    private final WatchlogConfig config;
    private final NotificationService notifications;
    private final Map<UUID, Map<Material, Integer>> previous = new HashMap<>();
    private BukkitTask periodicTask;

    public InventoryMonitor(
            JavaPlugin plugin,
            WatchlistRepository repository,
            WatchlogConfig config,
            NotificationService notifications
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.config = config;
        this.notifications = notifications;
    }

    public void start() {
        periodicTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::scanOnlinePlayers, config.inventoryIntervalTicks(), config.inventoryIntervalTicks());
    }

    public void stop() {
        if (periodicTask != null) {
            periodicTask.cancel();
            periodicTask = null;
        }
        previous.clear();
    }

    public void forget(UUID uuid) {
        previous.remove(uuid);
    }

    public void scanSoon(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> scan(player));
    }

    private void scanOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            scan(player);
        }
    }

    private void scan(Player player) {
        UUID uuid = player.getUniqueId();
        if (!player.isOnline() || !repository.contains(uuid)) {
            previous.remove(uuid);
            return;
        }
        Map<Material, Integer> now = count(player.getInventory().getStorageContents());
        Map<Material, Integer> before = previous.getOrDefault(uuid, Map.of());
        for (Map.Entry<Material, Integer> trigger : config.inventoryThresholds().entrySet()) {
            int threshold = trigger.getValue();
            int oldAmount = before.getOrDefault(trigger.getKey(), 0);
            int newAmount = now.getOrDefault(trigger.getKey(), 0);
            if (oldAmount < threshold && newAmount >= threshold) {
                notifications.publish(WatchEvent.inventory(
                        uuid, player.getName(), trigger.getKey().name(), newAmount));
            }
        }
        previous.put(uuid, now);
    }

    private static Map<Material, Integer> count(ItemStack[] contents) {
        Map<Material, Integer> result = new EnumMap<>(Material.class);
        for (ItemStack stack : contents) {
            if (stack != null && !stack.getType().isAir()) {
                result.merge(stack.getType(), stack.getAmount(), Integer::sum);
            }
        }
        return result;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        scanSoon(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        Entity entity = event.getEntity();
        if (entity instanceof Player player && repository.contains(player.getUniqueId())) {
            scanSoon(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && repository.contains(player.getUniqueId())) {
            scanSoon(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && repository.contains(player.getUniqueId())) {
            scanSoon(player);
        }
    }
}
