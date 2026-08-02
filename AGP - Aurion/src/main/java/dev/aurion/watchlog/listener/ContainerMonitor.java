package dev.aurion.watchlog.listener;

import dev.aurion.watchlog.config.WatchlogConfig;
import dev.aurion.watchlog.coreprotect.CoreProtectHook;
import dev.aurion.watchlog.notify.NotificationService;
import dev.aurion.watchlog.notify.WatchEvent;
import dev.aurion.watchlog.storage.WatchlistRepository;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class ContainerMonitor implements Listener {
    private final JavaPlugin plugin;
    private final WatchlistRepository repository;
    private final WatchlogConfig config;
    private final CoreProtectHook coreProtect;
    private final NotificationService notifications;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public ContainerMonitor(
            JavaPlugin plugin,
            WatchlistRepository repository,
            WatchlogConfig config,
            CoreProtectHook coreProtect,
            NotificationService notifications
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.config = config;
        this.coreProtect = coreProtect;
        this.notifications = notifications;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !repository.contains(player.getUniqueId())) {
            return;
        }
        Inventory inventory = event.getView().getTopInventory();
        if (inventory.getType() == InventoryType.ENDER_CHEST) {
            return;
        }
        Location location = inventory.getLocation();
        if (location == null || location.getWorld() == null) {
            return;
        }
        Block block = location.getBlock();
        Optional<String> resolved = coreProtect.resolveOwner(block, config);
        if (resolved.isPresent() && resolved.get().equalsIgnoreCase(player.getName())) {
            return;
        }
        if (resolved.isEmpty() && config.unknownOwnerPolicy() == WatchlogConfig.UnknownOwnerPolicy.SKIP) {
            return;
        }
        String owner = resolved.orElse("неизвестен");
        sessions.put(player.getUniqueId(), new Session(
                inventory, location.clone(), owner, snapshot(inventory), false, false));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Session session = sessions.get(player.getUniqueId());
        if (session != null && event.getView().getTopInventory().equals(session.inventory())) {
            scheduleDiff(player, session, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Session session = sessions.get(player.getUniqueId());
        if (session != null && event.getView().getTopInventory().equals(session.inventory())) {
            scheduleDiff(player, session, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        Session session = sessions.get(player.getUniqueId());
        if (session != null && event.getView().getTopInventory().equals(session.inventory())) {
            scheduleDiff(player, session, true);
        }
    }

    private void scheduleDiff(Player player, Session session, boolean closeAfter) {
        session.closeAfter(session.closeAfter() || closeAfter);
        if (session.pending()) {
            return;
        }
        session.pending(true);
        Bukkit.getScheduler().runTask(plugin, () -> compare(player, session));
    }

    private void compare(Player player, Session session) {
        Session active = sessions.get(player.getUniqueId());
        if (active != session) {
            return;
        }
        Map<Material, Integer> now = snapshot(session.inventory());
        for (Map.Entry<Material, Integer> old : session.baseline().entrySet()) {
            int removed = old.getValue() - now.getOrDefault(old.getKey(), 0);
            if (removed > 0) {
                notifications.publish(WatchEvent.container(
                        player.getUniqueId(),
                        player.getName(),
                        old.getKey().name(),
                        removed,
                        session.owner(),
                        session.location()
                ));
            }
        }
        session.baseline(now);
        session.pending(false);
        if (session.closeAfter()) {
            sessions.remove(player.getUniqueId());
        }
    }

    private static Map<Material, Integer> snapshot(Inventory inventory) {
        Map<Material, Integer> result = new EnumMap<>(Material.class);
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack != null && !stack.getType().isAir()) {
                result.merge(stack.getType(), stack.getAmount(), Integer::sum);
            }
        }
        return result;
    }

    private static final class Session {
        private final Inventory inventory;
        private final Location location;
        private final String owner;
        private Map<Material, Integer> baseline;
        private boolean pending;
        private boolean closeAfter;

        private Session(
                Inventory inventory,
                Location location,
                String owner,
                Map<Material, Integer> baseline,
                boolean pending,
                boolean closeAfter
        ) {
            this.inventory = inventory;
            this.location = location;
            this.owner = owner;
            this.baseline = baseline;
            this.pending = pending;
            this.closeAfter = closeAfter;
        }

        Inventory inventory() { return inventory; }
        Location location() { return location; }
        String owner() { return owner; }
        Map<Material, Integer> baseline() { return baseline; }
        void baseline(Map<Material, Integer> value) { baseline = value; }
        boolean pending() { return pending; }
        void pending(boolean value) { pending = value; }
        boolean closeAfter() { return closeAfter; }
        void closeAfter(boolean value) { closeAfter = value; }
    }
}
