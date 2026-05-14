package me.sekval.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.*;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class SqlTokenStorage implements TokenStorage {

    private final JavaPlugin plugin;
    private final String url;
    private final String user;
    private final String password;
    private final String prefix;

    private final HikariDataSource ds;

    public SqlTokenStorage(JavaPlugin plugin, String url, String user, String password, String prefix) {
        this.plugin = plugin;
        this.url = url;
        this.user = user == null ? "" : user;
        this.password = password == null ? "" : password;
        this.prefix = (prefix == null || prefix.isBlank()) ? "sg_" : prefix;

        this.ds = createPool();
        init();
    }

    private boolean isMySql() {
        return url.startsWith("jdbc:mysql") || url.startsWith("jdbc:mariadb");
    }

    private boolean isSqlite() {
        return url.startsWith("jdbc:sqlite");
    }

    private HikariDataSource createPool() {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(url);

        if (!user.isBlank()) {
            cfg.setUsername(user);
            cfg.setPassword(password);
        }

        cfg.setPoolName("SekvalGrant-SQL");
        cfg.setMaximumPoolSize(isSqlite() ? 1 : 10);
        cfg.setMinimumIdle(isSqlite() ? 1 : 2);
        cfg.setConnectionTimeout(10_000);
        cfg.setValidationTimeout(5_000);
        cfg.setConnectionTestQuery("SELECT 1");

        if (isMySql()) {
            cfg.addDataSourceProperty("cachePrepStmts", "true");
            cfg.addDataSourceProperty("prepStmtCacheSize", "250");
            cfg.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        }

        return new HikariDataSource(cfg);
    }

    private Connection conn() throws SQLException {
        return ds.getConnection();
    }

    private String tTokens() { return prefix + "tokens"; }
    private String tSettings() { return prefix + "settings"; }
    private String tStats() { return prefix + "stats"; }

    private void init() {
        try (Connection c = conn(); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + tTokens() + " (player_key VARCHAR(64) NOT NULL, grp VARCHAR(64) NOT NULL, amount INT NOT NULL, PRIMARY KEY(player_key, grp))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + tSettings() + " (player_key VARCHAR(64) NOT NULL PRIMARY KEY, gifts_enabled INT NOT NULL DEFAULT 1)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS " + tStats() + " (player_key VARCHAR(64) NOT NULL, grp VARCHAR(64) NOT NULL, amount INT NOT NULL, PRIMARY KEY(player_key, grp))");
        } catch (SQLException e) {
            plugin.getLogger().severe("[SekvalGrant] SQL init failed: " + e.getMessage());
        }
    }

    @Override public void reload() {}

    @Override
    public void close() {
        try { ds.close(); } catch (Throwable ignored) {}
    }

    @Override
    public int getTokens(String playerKey, String group) {
        String q = "SELECT amount FROM " + tTokens() + " WHERE player_key=? AND grp=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            ps.setString(2, group);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL getTokens failed: " + e.getMessage());
            return 0;
        }
    }

    @Override
    public Map<String, Integer> getAllTokens(String playerKey) {
        String q = "SELECT grp, amount FROM " + tTokens() + " WHERE player_key=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> out = new HashMap<>();
                while (rs.next()) out.put(rs.getString(1), rs.getInt(2));
                return out;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL getAllTokens failed: " + e.getMessage());
            return Collections.emptyMap();
        }
    }

    @Override
    public void addToken(String playerKey, String group, int amount) {
        if (amount == 0) return;

        String up = "INSERT INTO " + tTokens() + " (player_key, grp, amount) VALUES(?,?,?) " +
                "ON CONFLICT(player_key, grp) DO UPDATE SET amount=amount+excluded.amount";

        if (isMySql()) {
            up = "INSERT INTO " + tTokens() + " (player_key, grp, amount) VALUES(?,?,?) " +
                    "ON DUPLICATE KEY UPDATE amount=amount+VALUES(amount)";
        }

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(up)) {
            ps.setString(1, playerKey);
            ps.setString(2, group);
            ps.setInt(3, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL addToken failed: " + e.getMessage());
        }
    }

    @Override
    public void setTokens(String playerKey, String group, int amount) {
        if (amount < 0) amount = 0;

        String sql = "INSERT INTO " + tTokens() + " (player_key, grp, amount) VALUES(?,?,?) " +
                "ON CONFLICT(player_key, grp) DO UPDATE SET amount=excluded.amount";

        if (isMySql()) {
            sql = "INSERT INTO " + tTokens() + " (player_key, grp, amount) VALUES(?,?,?) " +
                    "ON DUPLICATE KEY UPDATE amount=VALUES(amount)";
        }

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, playerKey);
            ps.setString(2, group);
            ps.setInt(3, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL setTokens failed: " + e.getMessage());
        }
    }

    @Override
    public boolean takeToken(String playerKey, String group, int amount) {
        if (amount <= 0) return true;
        try (Connection c = conn()) {
            c.setAutoCommit(false);

            int cur;
            try (PreparedStatement ps = c.prepareStatement("SELECT amount FROM " + tTokens() + " WHERE player_key=? AND grp=?")) {
                ps.setString(1, playerKey);
                ps.setString(2, group);
                try (ResultSet rs = ps.executeQuery()) {
                    cur = rs.next() ? rs.getInt(1) : 0;
                }
            }

            if (cur < amount) {
                c.rollback();
                return false;
            }

            try (PreparedStatement ps = c.prepareStatement("UPDATE " + tTokens() + " SET amount=? WHERE player_key=? AND grp=?")) {
                ps.setInt(1, cur - amount);
                ps.setString(2, playerKey);
                ps.setString(3, group);
                ps.executeUpdate();
            }

            c.commit();
            return true;

        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL takeToken failed: " + e.getMessage());
            return false;
        }
    }

    @Override
    public boolean isGiftsEnabled(String playerKey) {
        String q = "SELECT gifts_enabled FROM " + tSettings() + " WHERE player_key=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            try (ResultSet rs = ps.executeQuery()) {
                return !rs.next() || rs.getInt(1) != 0;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL isGiftsEnabled failed: " + e.getMessage());
            return true;
        }
    }

    @Override
    public void setGiftsEnabled(String playerKey, boolean enabled) {
        String up = "INSERT INTO " + tSettings() + " (player_key, gifts_enabled) VALUES(?,?) " +
                "ON CONFLICT(player_key) DO UPDATE SET gifts_enabled=excluded.gifts_enabled";

        if (isMySql()) {
            up = "INSERT INTO " + tSettings() + " (player_key, gifts_enabled) VALUES(?,?) " +
                    "ON DUPLICATE KEY UPDATE gifts_enabled=VALUES(gifts_enabled)";
        }

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(up)) {
            ps.setString(1, playerKey);
            ps.setInt(2, enabled ? 1 : 0);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL setGiftsEnabled failed: " + e.getMessage());
        }
    }

    @Override
    public int getGrantSizeTotal(String playerKey) {
        String q = "SELECT SUM(amount) FROM " + tStats() + " WHERE player_key=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL getGrantSizeTotal failed: " + e.getMessage());
            return 0;
        }
    }

    @Override
    public int getGrantSizeGroup(String playerKey, String group) {
        String q = "SELECT amount FROM " + tStats() + " WHERE player_key=? AND grp=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            ps.setString(2, group);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL getGrantSizeGroup failed: " + e.getMessage());
            return 0;
        }
    }

    @Override
    public Map<String, Integer> getAllGrantSize(String playerKey) {
        String q = "SELECT grp, amount FROM " + tStats() + " WHERE player_key=?";
        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(q)) {
            ps.setString(1, playerKey);
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> out = new HashMap<>();
                while (rs.next()) out.put(rs.getString(1), rs.getInt(2));
                return out;
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL getAllGrantSize failed: " + e.getMessage());
            return Collections.emptyMap();
        }
    }

    @Override
    public void addGrantSize(String playerKey, String group, int amount) {
        if (amount <= 0) return;

        String up = "INSERT INTO " + tStats() + " (player_key, grp, amount) VALUES(?,?,?) " +
                "ON CONFLICT(player_key, grp) DO UPDATE SET amount=amount+excluded.amount";

        if (isMySql()) {
            up = "INSERT INTO " + tStats() + " (player_key, grp, amount) VALUES(?,?,?) " +
                    "ON DUPLICATE KEY UPDATE amount=amount+VALUES(amount)";
        }

        try (Connection c = conn(); PreparedStatement ps = c.prepareStatement(up)) {
            ps.setString(1, playerKey);
            ps.setString(2, group);
            ps.setInt(3, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("[SekvalGrant] SQL addGrantSize failed: " + e.getMessage());
        }
    }
}
