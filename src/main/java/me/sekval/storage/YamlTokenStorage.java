package me.sekval.storage;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class YamlTokenStorage implements TokenStorage {

    private final File file;
    private FileConfiguration cfg;

    private final Object lock = new Object();
    private volatile boolean dirty = false;

    public YamlTokenStorage(File dataFolder) {
        this.file = new File(dataFolder, "tokens.yml");
        setup();
    }

    private void setup() {
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        cfg = YamlConfiguration.loadConfiguration(file);
    }

    public void startAutosave(JavaPlugin plugin) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> {
            if (!dirty) return;
            saveNow();
        }, 20L * 10, 20L * 10);
    }

    public void flush() {
        saveNow();
    }

    @Override
    public void reload() {
        synchronized (lock) {
            cfg = YamlConfiguration.loadConfiguration(file);
            dirty = false;
        }
    }

    private String tokPath(String key, String group) {
        return key + ".tokens." + group;
    }

    private void markDirty() {
        dirty = true;
    }

    private void saveNow() {
        synchronized (lock) {
            if (!dirty) return;
            try {
                cfg.save(file);
                dirty = false;
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public int getTokens(String playerKey, String group) {
        synchronized (lock) {
            return cfg.getInt(tokPath(playerKey, group), 0);
        }
    }

    @Override
    public Map<String, Integer> getAllTokens(String playerKey) {
        synchronized (lock) {
            ConfigurationSection sec = cfg.getConfigurationSection(playerKey + ".tokens");
            if (sec == null) return Collections.emptyMap();
            Map<String, Integer> out = new HashMap<>();
            for (String k : sec.getKeys(false)) out.put(k, sec.getInt(k, 0));
            return out;
        }
    }

    @Override
    public void addToken(String playerKey, String group, int amount) {
        if (amount == 0) return;
        synchronized (lock) {
            int cur = cfg.getInt(tokPath(playerKey, group), 0);
            cfg.set(tokPath(playerKey, group), cur + amount);
            markDirty();
        }
    }

    @Override
    public void setTokens(String playerKey, String group, int amount) {
        synchronized (lock) {
            if (amount < 0) amount = 0;
            cfg.set(tokPath(playerKey, group), amount);
            markDirty();
        }
    }

    @Override
    public boolean takeToken(String playerKey, String group, int amount) {
        if (amount <= 0) return true;
        synchronized (lock) {
            int cur = cfg.getInt(tokPath(playerKey, group), 0);
            if (cur < amount) return false;
            cfg.set(tokPath(playerKey, group), cur - amount);
            markDirty();
            return true;
        }
    }

    @Override
    public boolean isGiftsEnabled(String playerKey) {
        synchronized (lock) {
            return cfg.getBoolean(playerKey + ".toggle", true);
        }
    }

    @Override
    public void setGiftsEnabled(String playerKey, boolean enabled) {
        synchronized (lock) {
            cfg.set(playerKey + ".toggle", enabled);
            markDirty();
        }
    }

    @Override
    public int getGrantSizeTotal(String playerKey) {
        synchronized (lock) {
            return cfg.getInt(playerKey + ".grant_size.total", 0);
        }
    }

    @Override
    public int getGrantSizeGroup(String playerKey, String group) {
        synchronized (lock) {
            return cfg.getInt(playerKey + ".grant_size.groups." + group, 0);
        }
    }

    @Override
    public Map<String, Integer> getAllGrantSize(String playerKey) {
        synchronized (lock) {
            ConfigurationSection sec = cfg.getConfigurationSection(playerKey + ".grant_size.groups");
            if (sec == null) return Collections.emptyMap();
            Map<String, Integer> out = new HashMap<>();
            for (String k : sec.getKeys(false)) out.put(k, sec.getInt(k, 0));
            return out;
        }
    }

    @Override
    public void addGrantSize(String playerKey, String group, int amount) {
        if (amount <= 0) return;
        synchronized (lock) {
            int total = cfg.getInt(playerKey + ".grant_size.total", 0);
            int grp = cfg.getInt(playerKey + ".grant_size.groups." + group, 0);
            cfg.set(playerKey + ".grant_size.total", total + amount);
            cfg.set(playerKey + ".grant_size.groups." + group, grp + amount);
            markDirty();
        }
    }
}