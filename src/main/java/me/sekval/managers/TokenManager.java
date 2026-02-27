package me.sekval.managers;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import me.sekval.SekvalGrant;

public class TokenManager {

    private final SekvalGrant plugin;
    private File file;
    private FileConfiguration config;

    public TokenManager(SekvalGrant plugin) {
        this.plugin = plugin;
        setup();
    }

    private void setup() {
        file = new File(plugin.getDataFolder(), "tokens.yml");

        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        config = YamlConfiguration.loadConfiguration(file);
    }

    public void reload() {
        config = YamlConfiguration.loadConfiguration(file);
    }

    public int getTokens(UUID uuid, String group) {
        return config.getInt(uuid + "." + group, 0);
    }

    public void addToken(UUID uuid, String group, int amount) {
        int current = getTokens(uuid, group);
        config.set(uuid + "." + group, current + amount);
        save();
    }

    public boolean takeToken(UUID uuid, String group, int amount) {
        int current = getTokens(uuid, group);
        if (amount <= 0) return true;
        if (current < amount) return false;
        config.set(uuid + "." + group, current - amount);
        save();
        return true;
    }

    public void removeToken(UUID uuid, String group, int amount) {
        int current = getTokens(uuid, group);
        int newAmount = Math.max(0, current - amount);
        config.set(uuid + "." + group, newAmount);
        save();
    }

    private void save() {
        try {
            config.save(file);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}