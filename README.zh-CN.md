<div align="center">
  
# 👁️ Watchlog

**适用于 Paper/Leaf 1.21.11 的高级玩家监控与物品栏检查插件**

[🇺🇸 English](README.md) | [🇷🇺 Русский](README.ru.md) | [🇨🇳 中文](README.zh-CN.md)

[![Java 21](https://img.shields.io/badge/Java-21-orange.svg?style=for-the-badge&logo=java)](https://adoptium.net/)
[![Paper API](https://img.shields.io/badge/Paper-1.21.11-blue.svg?style=for-the-badge)](https://papermc.io/)
[![SQLite](https://img.shields.io/badge/SQLite-数据库-003B57.svg?style=for-the-badge&logo=sqlite)](https://www.sqlite.org/)
[![CoreProtect](https://img.shields.io/badge/CoreProtect-集成支持-2D88FF.svg?style=for-the-badge)](https://www.spigotmc.org/resources/coreprotect.8631/)

</div>

---

Watchlog 是一款专为 Leaf/Paper 1.21.11 服务器设计的审核插件。它可以让管理员维护一个持久的监控名单（Watchlist），追踪可疑玩家物品栏中出现的高危物品，并记录从他人容器中取走物品的行为。

> Watchlog 的作用是为管理员提供需要人工介入核实的信号，而非作为违规的自动判定证据。

## ✨ 核心特性

- 🗄️ **持久化监控名单：** 数据存储在 SQLite 中（保存玩家 UUID、昵称、添加者、时间及原因）。
- 🎒 **物品栏检查：** 在玩家登录、拾取物品、点击物品栏以及定时周期内进行验证。
- 📦 **容器追踪：** 当外来容器中的物品减少时进行检测（利用 **CoreProtect** 推断容器的主人）。
- 🎯 **触发物品：** 可自定义可疑物品列表及贵重资源的阈值上限。
- 💬 **通知系统：** 为管理员提供游戏内聊天警报，支持异步 **Discord Webhooks** 推送。
- ⏱️ **智能冷却：** 对频繁的通知进行分组，防止刷屏，同时确保日志记录的完整性。

## 💻 插件指令

| 指令 | 描述 | 权限要求 |
|---|---|---|
| `/watch <玩家> [原因]` | 将玩家添加到监控名单 | `watchlog.admin` |
| `/unwatch <玩家>` | 将玩家移出监控名单 | `watchlog.admin` |
| `/watchlist` | 查看当前的监控名单 | `watchlog.admin` |

*(玩家需要 `watchlog.notify` 权限才能接收游戏内警报)*

## 🚀 安装指南

1. 确保您的服务器正在运行 **Java 21** 和 **Paper/Leaf 1.21.11**。
2. （可选但推荐）安装 **CoreProtect 24.0+** 以便追踪容器的所有者。
3. 将 `Watchlog-1.0.0.jar` 放入您的 `plugins` 文件夹中。
4. 启动服务器，配置 `plugins/Watchlog/config.yml`，然后重启服务器。

## ⚙️ 配置文件
在配置文件中，您可以定义触发物品（例如：`LAVA_BUCKET`, `TNT`）和数量阈值（例如：`DIAMOND: 64`）。您可以独立开启或关闭 `inventory` (物品栏) 和 `containers` (容器) 模块，并在 `notifications` 部分配置您的 Discord webhook URL。

## 🛠️ 源码编译
```bash
mvn clean package
```
编译完成的插件（包含嵌入的 SQLite JDBC）将生成在 `target/` 目录中。
