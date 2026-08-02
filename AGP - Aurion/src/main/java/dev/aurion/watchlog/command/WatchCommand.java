package dev.aurion.watchlog.command;

import dev.aurion.watchlog.listener.InventoryMonitor;
import dev.aurion.watchlog.model.WatchEntry;
import dev.aurion.watchlog.storage.WatchlistRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class WatchCommand implements CommandExecutor, TabCompleter {
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final WatchlistRepository repository;
    private final InventoryMonitor inventoryMonitor;

    public WatchCommand(WatchlistRepository repository, InventoryMonitor inventoryMonitor) {
        this.repository = repository;
        this.inventoryMonitor = inventoryMonitor;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("watchlog.admin")) {
            sender.sendMessage(Component.text("Недостаточно прав.", NamedTextColor.RED));
            return true;
        }
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "watch" -> watch(sender, args);
            case "unwatch" -> unwatch(sender, args);
            case "watchlist" -> list(sender);
            default -> false;
        };
    }

    private boolean watch(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("Использование: /watch <ник> [причина]", NamedTextColor.YELLOW));
            return true;
        }
        String targetName = args[0];
        Optional<WatchEntry> existing = repository.findByName(targetName);
        UUID targetUuid;
        String canonicalName;
        if (existing.isPresent()) {
            targetUuid = existing.get().uuid();
            canonicalName = existing.get().lastName();
        } else {
            OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
            targetUuid = target.getUniqueId();
            canonicalName = target.getName() == null ? targetName : target.getName();
        }
        String reason = args.length > 1
                ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                : null;
        UUID adderUuid = sender instanceof Player player ? player.getUniqueId() : null;
        repository.add(new WatchEntry(
                targetUuid, canonicalName, adderUuid, sender.getName(), Instant.now(), reason));
        sender.sendMessage(Component.text(
                canonicalName + " добавлен в список наблюдения"
                        + (reason == null ? "." : ". Причина: " + reason),
                NamedTextColor.GREEN
        ));
        Player online = Bukkit.getPlayer(targetUuid);
        if (online != null && inventoryMonitor != null) {
            inventoryMonitor.forget(targetUuid);
            inventoryMonitor.scanSoon(online);
        }
        return true;
    }

    private boolean unwatch(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Использование: /unwatch <ник>", NamedTextColor.YELLOW));
            return true;
        }
        Optional<WatchEntry> entry = repository.findByName(args[0]);
        if (entry.isEmpty()) {
            sender.sendMessage(Component.text("Игрок не найден в watchlist.", NamedTextColor.RED));
            return true;
        }
        repository.remove(entry.get().uuid());
        if (inventoryMonitor != null) {
            inventoryMonitor.forget(entry.get().uuid());
        }
        sender.sendMessage(Component.text(
                entry.get().lastName() + " удалён из списка наблюдения.", NamedTextColor.GREEN));
        return true;
    }

    private boolean list(CommandSender sender) {
        List<WatchEntry> entries = repository.findAll();
        if (entries.isEmpty()) {
            sender.sendMessage(Component.text("Список наблюдения пуст.", NamedTextColor.GRAY));
            return true;
        }
        sender.sendMessage(Component.text("Watchlist (" + entries.size() + "):", NamedTextColor.GOLD));
        for (WatchEntry entry : entries) {
            String reason = entry.reason() == null ? "" : " — " + entry.reason();
            sender.sendMessage(Component.text(
                    "• " + entry.lastName() + " | " + entry.addedByName() + " | "
                            + DATE.format(entry.addedAt()) + reason,
                    NamedTextColor.YELLOW
            ));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("watchlog.admin") || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        if (command.getName().equalsIgnoreCase("unwatch")) {
            return repository.findAll().stream()
                    .map(WatchEntry::lastName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        if (command.getName().equalsIgnoreCase("watch")) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
