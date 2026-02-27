package me.sekval.managers;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import me.sekval.SekvalGrant;
import me.sekval.utils.ColorUtil;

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


    /**
     * Получить строку как есть (без "Missing message"), с дефолтом.
     * Удобно для внутренних настроек (например, plural rules).
     */
    public String getRaw(String path, String def) {
        return lang.getString(path, def);
    }
}
