<div align="center">
  
# 👁️ Watchlog

**Advanced player monitoring and inventory inspection plugin for Paper/Leaf 1.21.11**

[🇺🇸 English](README.md) | [🇷🇺 Русский](README.ru.md) | [🇨🇳 中文](README.zh-CN.md)

[![Java 21](https://img.shields.io/badge/Java-21-orange.svg?style=for-the-badge&logo=java)](https://adoptium.net/)
[![Paper API](https://img.shields.io/badge/Paper-1.21.11-blue.svg?style=for-the-badge)](https://papermc.io/)
[![SQLite](https://img.shields.io/badge/SQLite-Database-003B57.svg?style=for-the-badge&logo=sqlite)](https://www.sqlite.org/)
[![CoreProtect](https://img.shields.io/badge/CoreProtect-Integration-2D88FF.svg?style=for-the-badge)](https://www.spigotmc.org/resources/coreprotect.8631/)

</div>

---

Watchlog is a moderation plugin for Leaf/Paper 1.21.11 servers designed to keep a persistent watchlist of suspicious players. It tracks the appearance of suspicious items in their inventories and logs when items are taken from presumably stolen containers.

> Watchlog serves as a signal for additional manual moderation, not as automated proof of rule-breaking.

## ✨ Features

- 🗄️ **Persistent Watchlist:** Stored in SQLite (saves UUIDs, names, author, time, and reasons).
- 🎒 **Inventory Checks:** Validates inventories on login, item pickup, clicks, and periodically.
- 📦 **Container Tracking:** Detects when items decrease in foreign containers (uses **CoreProtect** to infer container owners).
- 🎯 **Trigger Items:** Configurable list of suspicious items and threshold limits for valuable resources.
- 💬 **Notifications:** In-game chat alerts for moderators and optional asynchronous **Discord Webhooks**.
- ⏱️ **Smart Cooldowns:** Groups frequent notifications to prevent chat spam without losing log data.

## 💻 Commands

| Command | Description | Permission |
|---|---|---|
| `/watch <player> [reason]` | Add a player to the watchlist | `watchlog.admin` |
| `/unwatch <player>` | Remove a player from the watchlist | `watchlog.admin` |
| `/watchlist` | Show the current watchlist | `watchlog.admin` |

*(Users need `watchlog.notify` to receive in-game alerts)*

## 🚀 Installation

1. Ensure your server runs **Java 21** and **Paper/Leaf 1.21.11**.
2. (Optional but recommended) Install **CoreProtect 24.0+** for container owner tracking.
3. Drop `Watchlog-1.0.0.jar` into your `plugins` folder.
4. Start the server, configure `plugins/Watchlog/config.yml`, and restart.

## ⚙️ Configuration
The configuration allows you to define trigger items (e.g. `LAVA_BUCKET`, `TNT`) and quantity thresholds (e.g. `DIAMOND: 64`). You can independently toggle the `inventory` and `containers` modules, and configure your Discord webhook URL in the `notifications` section.

## 🛠️ Building from source
```bash
mvn clean package
```
The compiled plugin (with shaded SQLite JDBC) will be available in the `target/` directory.
