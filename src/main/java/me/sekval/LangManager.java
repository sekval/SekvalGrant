package me.sekval;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public class LangManager {

    private final SekvalGrant plugin;
    private FileConfiguration lang;

    public LangManager(SekvalGrant plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        String langName = plugin.getConfig().getString("lang", "ru");
        File file = new File(plugin.getDataFolder() + "/lang", langName + ".yml");

        if (!file.exists()) {
            plugin.saveResource("lang/" + langName + ".yml", false);
        }

        lang = YamlConfiguration.loadConfiguration(file);
    }

    public String get(String path) {
        String msg = lang.getString(path, "Missing message: " + path);
        return ColorUtil.color(msg);
    }
}