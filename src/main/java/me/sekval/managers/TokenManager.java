package me.sekval.managers;

import me.sekval.SekvalGrant;
import me.sekval.storage.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TokenManager {

    private final SekvalGrant plugin;
    private TokenStorage storage;
    private PlayerKeyResolver keyResolver;

    private final ConcurrentHashMap<UUID, String> keyCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> giftsCache = new ConcurrentHashMap<>();

    // async stats cache
    private final ConcurrentHashMap<UUID, StatsSnapshot> statsCache = new ConcurrentHashMap<>();
    private volatile int statsTaskId = -1;
    private static final long STATS_REFRESH_MS = 30_000L;

    public TokenManager(SekvalGrant plugin) {
        this.plugin = plugin;
        setup();
    }

    private void setup() {
        StorageType type = StorageType.fromString(plugin.getConfig().getString("storage.type"));
        KeyType keyType = KeyType.fromString(plugin.getConfig().getString("storage.key"));
        this.keyResolver = new PlayerKeyResolver(keyType);

        keyCache.clear();
        giftsCache.clear();
        statsCache.clear();

        if (type == StorageType.SQL) {
            String url = plugin.getConfig().getString("storage.sql.url", "jdbc:sqlite:plugins/SekvalGrant/data.db");
            String user = plugin.getConfig().getString("storage.sql.user", "");
            String pass = plugin.getConfig().getString("storage.sql.password", "");
            String prefix = plugin.getConfig().getString("storage.sql.table-prefix", "sg_");

            try {
                this.storage = new SqlTokenStorage(plugin, url, user, pass, prefix);
                plugin.getLogger().info("[SekvalGrant] Storage: SQL (pool) url=" + url + " key=" + keyType);
                return;
            } catch (Throwable t) {
                plugin.getLogger().severe("[SekvalGrant] Failed to init SQL storage, fallback to YAML: " + t.getMessage());
            }
        }

        this.storage = new YamlTokenStorage(plugin.getDataFolder());
        plugin.getLogger().info("[SekvalGrant] Storage: YAML key=" + keyType);
    }

    public void reload() {
        stopAsyncStats();
        storage.close();
        setup();
        storage.reload();
    }

    public void shutdown() {
        stopAsyncStats();
        flushIfYaml();
        storage.close();
    }

    // YAML autosave
    public void startAutosaveIfYaml(JavaPlugin plugin) {
        if (storage instanceof YamlTokenStorage y) y.startAutosave(plugin);
    }

    public void flushIfYaml() {
        if (storage instanceof YamlTokenStorage y) y.flush();
    }

    // key
    public String key(UUID uuid) {
        return keyCache.computeIfAbsent(uuid, id -> {
            OfflinePlayer off = Bukkit.getOfflinePlayer(id);
            return keyResolver.key(id, off.getName());
        });
    }

    public String key(Player p) {
        String resolved = keyResolver.key(p);
        keyCache.put(p.getUniqueId(), resolved);
        return resolved;
    }

    public String keyFromName(String name) {
        return keyResolver.keyFromName(name);
    }

    public void warmupKey(Player p) {
        keyCache.put(p.getUniqueId(), keyResolver.key(p.getUniqueId(), p.getName()));
    }

    // tokens
    public int getTokens(UUID uuid, String group) {
        return storage.getTokens(key(uuid), group);
    }

    public int getTokensByName(String playerName, String group) {
        return storage.getTokens(keyFromName(playerName), group);
    }

    public Map<String, Integer> getAllTokens(UUID uuid) {
        Map<String, Integer> m = storage.getAllTokens(key(uuid));
        return m == null ? Collections.emptyMap() : m;
    }

    public void addToken(UUID uuid, String group, int amount) {
        storage.addToken(key(uuid), group, amount);
    }

    public void setTokens(UUID uuid, String group, int amount) {
        storage.setTokens(key(uuid), group, amount);
    }

    public boolean takeToken(UUID uuid, String group, int amount) {
        return storage.takeToken(key(uuid), group, amount);
    }

    // gifts toggle cache
    public boolean isGiftsEnabled(UUID uuid) {
        return storage.isGiftsEnabled(key(uuid));
    }

    public boolean isGiftsEnabledByName(String playerName) {
        return storage.isGiftsEnabled(keyFromName(playerName));
    }

    public boolean isGiftsEnabledCached(UUID uuid) {
        Boolean v = giftsCache.get(uuid);
        if (v != null) return v;
        boolean loaded = storage.isGiftsEnabled(key(uuid));
        giftsCache.put(uuid, loaded);
        return loaded;
    }

    public void onJoinLoadGifts(Player p) {
        boolean loaded = storage.isGiftsEnabled(key(p.getUniqueId()));
        giftsCache.put(p.getUniqueId(), loaded);
    }

    public void onQuitRemove(Player p) {
        giftsCache.remove(p.getUniqueId());
        keyCache.remove(p.getUniqueId());
        statsCache.remove(p.getUniqueId());
    }

    public void setGiftsEnabled(UUID uuid, boolean enabled) {
        storage.setGiftsEnabled(key(uuid), enabled);
        giftsCache.put(uuid, enabled);
    }

    public boolean toggleGifts(UUID uuid) {
        boolean now = !isGiftsEnabledCached(uuid);
        setGiftsEnabled(uuid, now);
        return now;
    }

    // stats (async cached)
    public int getGrantSizeTotal(UUID uuid) {
        StatsSnapshot s = statsCache.get(uuid);
        if (s != null && s.isFresh()) return s.total;
        return storage.getGrantSizeTotal(key(uuid));
    }

    public int getGrantSizeTotalByName(String playerName) {
        return storage.getGrantSizeTotal(keyFromName(playerName));
    }

    public int getGrantSizeGroup(UUID uuid, String group) {
        StatsSnapshot s = statsCache.get(uuid);
        if (s != null && s.isFresh()) return s.byGroup.getOrDefault(group, 0);
        return storage.getGrantSizeGroup(key(uuid), group);
    }

    public int getGrantSizeGroupByName(String playerName, String group) {
        return storage.getGrantSizeGroup(keyFromName(playerName), group);
    }

    public void addGrantSize(UUID uuid, String group, int amount) {
        storage.addGrantSize(key(uuid), group, amount);
        StatsSnapshot s = statsCache.get(uuid);
        if (s != null) s.bump(group, amount);
    }

    public void startAsyncStats(JavaPlugin plugin) {
        stopAsyncStats();
        statsTaskId = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) refreshStats(p.getUniqueId());
        }, 20L, 20L * 30).getTaskId();
    }

    public void stopAsyncStats() {
        if (statsTaskId != -1) {
            Bukkit.getScheduler().cancelTask(statsTaskId);
            statsTaskId = -1;
        }
    }

    public void warmupStatsAsync(Player p) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> refreshStats(p.getUniqueId()));
    }

    private void refreshStats(UUID uuid) {
        try {
            String k = key(uuid);
            Map<String, Integer> byGroup = storage.getAllGrantSize(k);
            int total = 0;
            if (byGroup != null) {
                for (int v : byGroup.values()) total += v;
            }
            statsCache.put(uuid, new StatsSnapshot(total, byGroup));
        } catch (Throwable ignored) {}
    }

    private static final class StatsSnapshot {
        final int total;
        final Map<String, Integer> byGroup;
        volatile long ts;

        StatsSnapshot(int total, Map<String, Integer> byGroup) {
            this.total = total;
            this.byGroup = byGroup == null ? Collections.emptyMap() : new ConcurrentHashMap<>(byGroup);
            this.ts = System.currentTimeMillis();
        }

        boolean isFresh() {
            return System.currentTimeMillis() - ts <= STATS_REFRESH_MS;
        }

        void bump(String group, int amount) {
            if (amount <= 0) return;
            byGroup.merge(group, amount, Integer::sum);
            ts = System.currentTimeMillis();
        }
    }
}