package dev.aurion.watchlog;

import dev.aurion.watchlog.command.WatchCommand;
import dev.aurion.watchlog.config.WatchlogConfig;
import dev.aurion.watchlog.coreprotect.CoreProtectHook;
import dev.aurion.watchlog.listener.ContainerMonitor;
import dev.aurion.watchlog.listener.InventoryMonitor;
import dev.aurion.watchlog.notify.AuditLog;
import dev.aurion.watchlog.notify.NotificationService;
import dev.aurion.watchlog.storage.WatchlistRepository;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;

public final class WatchlogPlugin extends JavaPlugin {
    private WatchlistRepository repository;
    private InventoryMonitor inventoryMonitor;
    private NotificationService notifications;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        WatchlogConfig config = WatchlogConfig.load(getConfig(), getLogger());

        try {
            repository = new WatchlistRepository(
                    getDataFolder().toPath().resolve("watchlist.db"), getLogger());
        } catch (RuntimeException exception) {
            getLogger().severe(exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        AuditLog auditLog = new AuditLog(this, config.logFile());
        notifications = new NotificationService(this, config, auditLog);
        CoreProtectHook coreProtect = new CoreProtectHook(this);
        boolean coreProtectAvailable = coreProtect.hook();

        if (config.inventoryEnabled()) {
            inventoryMonitor = new InventoryMonitor(this, repository, config, notifications);
            getServer().getPluginManager().registerEvents(inventoryMonitor, this);
            inventoryMonitor.start();
        }

        if (config.containersEnabled()) {
            if (!coreProtectAvailable
                    && config.unknownOwnerPolicy() == WatchlogConfig.UnknownOwnerPolicy.SKIP) {
                getLogger().warning(
                        "Модуль контейнеров включён, но CoreProtect недоступен: "
                                + "проверки будут пропускаться.");
            }
            ContainerMonitor containerMonitor = new ContainerMonitor(
                    this, repository, config, coreProtect, notifications);
            getServer().getPluginManager().registerEvents(containerMonitor, this);
        }

        WatchCommand executor = new WatchCommand(repository, inventoryMonitor);
        registerCommand("watch", executor);
        registerCommand("unwatch", executor);
        registerCommand("watchlist", executor);
        getLogger().info("Watchlog включён. Записей в watchlist: " + repository.findAll().size());
    }

    private void registerCommand(String name, WatchCommand executor) {
        PluginCommand command = Objects.requireNonNull(
                getCommand(name), "Команда " + name + " отсутствует в plugin.yml");
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    @Override
    public void onDisable() {
        if (inventoryMonitor != null) {
            inventoryMonitor.stop();
        }
        if (notifications != null) {
            notifications.shutdown();
        }
        if (repository != null) {
            repository.close();
        }
    }
}
