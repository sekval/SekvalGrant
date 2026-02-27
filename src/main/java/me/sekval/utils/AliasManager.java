package me.sekval.utils;

import me.sekval.SekvalGrant;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;

import java.lang.reflect.Field;
import java.util.*;

/**
 * Регистрирует алиасы из config.yml динамически (через CommandMap).
 *
 * Почему так:
 * - setAliases() на PluginCommand НЕ обновляет CommandMap после старта сервера
 * - а Bukkit читает алиасы из plugin.yml только один раз при регистрации
 *
 * Поэтому мы создаём отдельные команды-обёртки (DynamicAliasCommand),
 * и регистрируем/удаляем их при enable/reload.
 */
public class AliasManager {

    private final SekvalGrant plugin;

    private final Set<String> registered = new HashSet<>();

    public AliasManager(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    public void registerFromConfig() {
        unregisterAll();

        registerAliases("grant", "grant");
        registerAliases("token", "token");
        registerAliases("sg", "sg");
    }

    public void unregisterAll() {
        CommandMap map = getCommandMap();
        if (map == null) return;

        // Удаляем из knownCommands
        Map<String, org.bukkit.command.Command> known = getKnownCommands(map);
        if (known == null) return;

        for (String name : registered) {
            known.remove(name);
            known.remove(plugin.getName().toLowerCase(Locale.ROOT) + ":" + name);
        }
        registered.clear();
    }

    private void registerAliases(String configKey, String baseCommand) {
        CommandMap map = getCommandMap();
        if (map == null) return;

        List<String> aliases = readAliases(configKey);
        for (String a : aliases) {
            if (a == null) continue;
            String alias = a.trim().toLowerCase(Locale.ROOT);
            if (alias.isEmpty()) continue;
            if (alias.equals(baseCommand)) continue;

            // если уже есть такая команда - не перезаписываем
            // Проверим, не занято ли имя
            if (getExistingCommand(alias) != null) {
                plugin.getLogger().warning("Alias '" + alias + "' не зарегистрирован: команда уже существует.");
                continue;
            }

            DynamicAliasCommand cmd = new DynamicAliasCommand(alias, baseCommand);
            map.register(plugin.getName().toLowerCase(Locale.ROOT), cmd);
            registered.add(alias);
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> readAliases(String key) {
        Object raw = plugin.getConfig().get("aliases." + key);
        if (raw == null) return List.of();

        if (raw instanceof List<?> list) {
            List<String> out = new ArrayList<>();
            for (Object o : list) out.add(String.valueOf(o));
            return out;
        }

        // строка
        String s = String.valueOf(raw);
        if (s.contains(",")) {
            String[] parts = s.split(",");
            List<String> out = new ArrayList<>();
            for (String p : parts) out.add(p.trim());
            return out;
        }
        return List.of(s);
    }


    private org.bukkit.command.Command getExistingCommand(String name) {
        CommandMap map = getCommandMap();
        if (map == null) return null;
        Map<String, org.bukkit.command.Command> known = getKnownCommands(map);
        if (known == null) return null;
        return known.get(name);
    }

    private CommandMap getCommandMap() {
        // fallback reflection
        try {
            Object server = Bukkit.getServer();
            Field f = server.getClass().getDeclaredField("commandMap");
            f.setAccessible(true);
            return (CommandMap) f.get(server);
        } catch (Throwable t) {
            plugin.getLogger().warning("Не удалось получить CommandMap для алиасов: " + t.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, org.bukkit.command.Command> getKnownCommands(CommandMap map) {
        try {
            Field f = map.getClass().getDeclaredField("knownCommands");
            f.setAccessible(true);
            return (Map<String, org.bukkit.command.Command>) f.get(map);
        } catch (Throwable t) {
            plugin.getLogger().warning("Не удалось получить knownCommands: " + t.getMessage());
            return null;
        }
    }
}