package me.sekval.managers;

import me.sekval.SekvalGrant;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Ensures that servers updating from older versions get new config keys
 * without having to delete config.yml manually.
 */
public final class ConfigMigrator {

    private ConfigMigrator() {}

    public static void migrate(SekvalGrant plugin) {
        FileConfiguration c = plugin.getConfig();
        boolean changed = false;

        // storage section (premium)
        if (!c.isConfigurationSection("storage")) {
            c.createSection("storage");
            changed = true;
        }
        if (!c.isString("storage.type")) {
            c.set("storage.type", "YAML");
            changed = true;
        }
        if (!c.isString("storage.key")) {
            c.set("storage.key", "UUID");
            changed = true;
        }

        if (!c.isConfigurationSection("storage.sql")) {
            c.createSection("storage.sql");
            changed = true;
        }
        if (!c.isString("storage.sql.url")) {
            c.set("storage.sql.url", "jdbc:sqlite:plugins/SekvalGrant/data.db");
            changed = true;
        }
        if (!c.isString("storage.sql.user")) {
            c.set("storage.sql.user", "");
            changed = true;
        }
        if (!c.isString("storage.sql.password")) {
            c.set("storage.sql.password", "");
            changed = true;
        }
        if (!c.isString("storage.sql.table-prefix")) {
            c.set("storage.sql.table-prefix", "sg_");
            changed = true;
        }

        if (changed) {
            plugin.saveConfig();
        }
    }
}
