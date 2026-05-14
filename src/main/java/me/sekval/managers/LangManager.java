package me.sekval.managers;

import me.sekval.SekvalGrant;
import me.sekval.utils.ColorUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LangManager {

    private final SekvalGrant plugin;
    private FileConfiguration lang;

    // cache for legacy String messages
    private final Map<String, String> stringCache = new ConcurrentHashMap<>();

    // cache for templates (raw text from yml)
    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    // MiniMessage + legacy component support
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final LegacyComponentSerializer legacySection =
            LegacyComponentSerializer.builder()
                    .character('§')
                    .hexColors()
                    .build();

    private static final Pattern AMP_HEX = Pattern.compile("(?i)&\\#([0-9a-f]{6})");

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

        // IMPORTANT: apply new lang immediately after reload
        stringCache.clear();
        templateCache.clear();
    }

    /**
     * Old behavior (compatible): returns legacy-colored String.
     * MiniMessage tags здесь не рендерятся (как и раньше).
     */
    public String get(String path) {
        return stringCache.computeIfAbsent(path, p -> {
            String msg = lang.getString(p, "Missing message: " + p);
            return ColorUtil.color(msg);
        });
    }

    /**
     * Raw template from yml without "Missing message" logic.
     */
    public String getRaw(String path, String def) {
        return lang.getString(path, def);
    }

    /**
     * New: return message as Component.
     * - If message contains "<...>" => MiniMessage
     * - Else legacy (& / &# / §) => Component
     *
     * You can still keep all messages editable in lang/*.yml.
     */
    public Component getComponent(String path) {
        String tpl = templateCache.computeIfAbsent(path, p ->
                lang.getString(p, "Missing message: " + p)
        );
        return parseToComponent(tpl);
    }

    /**
     * New: same as getComponent(), but replaces simple placeholders like {player}, {group}, etc.
     * Placeholders do NOT break MiniMessage because we escape < and > in values.
     */
    public Component getComponent(String path, Map<String, String> vars) {
        String tpl = templateCache.computeIfAbsent(path, p ->
                lang.getString(p, "Missing message: " + p)
        );
        if (vars != null && !vars.isEmpty()) {
            for (var e : vars.entrySet()) {
                String k = "{" + e.getKey() + "}";
                String v = escapeMini(e.getValue());
                tpl = tpl.replace(k, v);
            }
        }
        return parseToComponent(tpl);
    }

    private Component parseToComponent(String text) {
        if (text == null) return Component.empty();

        if (looksLikeMiniMessage(text)) {
            return mm.deserialize(text);
        }

        // legacy text -> Component
        String s = ampHexToSection(text);
        s = ChatColor.translateAlternateColorCodes('&', s);
        return legacySection.deserialize(s);
    }

    private boolean looksLikeMiniMessage(String s) {
        return s.contains("<") && s.contains(">");
    }

    private String ampHexToSection(String s) {
        Matcher m = AMP_HEX.matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String hex = m.group(1);
            m.appendReplacement(out, toSectionHex(hex));
        }
        m.appendTail(out);
        return out.toString();
    }

    private String toSectionHex(String hex6) {
        char[] c = hex6.toCharArray();
        return "§x§" + c[0] + "§" + c[1] + "§" + c[2] + "§" + c[3] + "§" + c[4] + "§" + c[5];
    }

    private String escapeMini(String s) {
        if (s == null) return "";
        return s.replace("<", "\\<").replace(">", "\\>");
    }
}