package dev.aurion.watchlog.storage;

import dev.aurion.watchlog.model.WatchEntry;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

public final class WatchlistRepository implements AutoCloseable {
    private final Logger logger;
    private Connection connection;

    public WatchlistRepository(Path databaseFile, Logger logger) {
        this.logger = logger;
        try {
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA busy_timeout=5000");
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS watchlist (
                          uuid TEXT PRIMARY KEY,
                          last_name TEXT NOT NULL,
                          added_by_uuid TEXT,
                          added_by_name TEXT NOT NULL,
                          added_at INTEGER NOT NULL,
                          reason TEXT
                        )
                        """);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_watchlist_name ON watchlist(last_name COLLATE NOCASE)");
            }
        } catch (ClassNotFoundException | SQLException exception) {
            throw new IllegalStateException("Не удалось открыть SQLite watchlist", exception);
        }
    }

    public synchronized void add(WatchEntry entry) {
        String sql = """
                INSERT INTO watchlist(uuid,last_name,added_by_uuid,added_by_name,added_at,reason)
                VALUES(?,?,?,?,?,?)
                ON CONFLICT(uuid) DO UPDATE SET
                  last_name=excluded.last_name,
                  added_by_uuid=excluded.added_by_uuid,
                  added_by_name=excluded.added_by_name,
                  added_at=excluded.added_at,
                  reason=excluded.reason
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, entry.uuid().toString());
            statement.setString(2, entry.lastName());
            statement.setString(3, entry.addedByUuid() == null ? null : entry.addedByUuid().toString());
            statement.setString(4, entry.addedByName());
            statement.setLong(5, entry.addedAt().toEpochMilli());
            statement.setString(6, entry.reason());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось добавить игрока в watchlist", exception);
        }
    }

    public synchronized boolean remove(UUID uuid) {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM watchlist WHERE uuid=?")) {
            statement.setString(1, uuid.toString());
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось удалить игрока из watchlist", exception);
        }
    }

    public synchronized boolean contains(UUID uuid) {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM watchlist WHERE uuid=?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось прочитать watchlist", exception);
        }
    }

    public synchronized Optional<WatchEntry> findByName(String name) {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM watchlist WHERE last_name=? COLLATE NOCASE LIMIT 1")) {
            statement.setString(1, name);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(read(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось прочитать watchlist", exception);
        }
    }

    public synchronized List<WatchEntry> findAll() {
        List<WatchEntry> entries = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM watchlist ORDER BY added_at DESC");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                entries.add(read(result));
            }
            return entries;
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось прочитать watchlist", exception);
        }
    }

    private WatchEntry read(ResultSet result) throws SQLException {
        String adderUuid = result.getString("added_by_uuid");
        return new WatchEntry(
                UUID.fromString(result.getString("uuid")),
                result.getString("last_name"),
                adderUuid == null ? null : UUID.fromString(adderUuid),
                result.getString("added_by_name"),
                Instant.ofEpochMilli(result.getLong("added_at")),
                result.getString("reason")
        );
    }

    @Override
    public synchronized void close() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException exception) {
            logger.warning("Не удалось закрыть SQLite: " + exception.getMessage());
        } finally {
            connection = null;
        }
    }
}
