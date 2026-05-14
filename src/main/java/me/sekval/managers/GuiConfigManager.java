package me.sekval.managers;

import me.sekval.utils.SkullUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GuiConfigManager {

    private final JavaPlugin plugin;
    private File file;
    private FileConfiguration cfg;

    // ===== Text parsing (MiniMessage + legacy) =====
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final LegacyComponentSerializer legacySection =
            LegacyComponentSerializer.builder()
                    .character('§')
                    .hexColors()
                    .build();

    private static final Pattern AMP_HEX = Pattern.compile("(?i)&\\#([0-9a-f]{6})");

    // ===== Caches =====
    private final Map<String, Component> textCache = new ConcurrentHashMap<>();
    private final Map<String, List<Component>> loreCache = new ConcurrentHashMap<>();
    private final Map<String, ItemStack> itemCache = new ConcurrentHashMap<>();

    public GuiConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "gui.yml");
        if (!file.exists()) {
            plugin.saveResource("gui.yml", false);
        }
        cfg = YamlConfiguration.loadConfiguration(file);

        // IMPORTANT: any change in gui.yml must apply after reload
        clearCaches();
    }

    public FileConfiguration get() {
        return cfg;
    }

    public void clearCaches() {
        textCache.clear();
        loreCache.clear();
        itemCache.clear();
    }

    // ===================== CACHED TEXT =====================

    public Component parseTextCached(String raw) {
        if (raw == null) return Component.empty();
        return textCache.computeIfAbsent(raw, this::parseTextNoCache);
    }

    public List<Component> parseLoreCached(List<String> rawLore) {
        if (rawLore == null || rawLore.isEmpty()) return List.of();
        // key by content to avoid holding list instances as keys
        String key = String.join("\n", rawLore);
        return loreCache.computeIfAbsent(key, k -> {
            List<Component> out = new ArrayList<>(rawLore.size());
            for (String line : rawLore) out.add(parseTextCached(line));
            return Collections.unmodifiableList(out);
        });
    }

    private Component parseTextNoCache(String text) {
        if (text == null) return Component.empty();

        if (looksLikeMiniMessage(text)) {
            return mm.deserialize(text);
        }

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

    // ===================== CACHED ITEMS =====================

    /**
     * Builds item from config section:
     * <path>.material, <path>.name, <path>.lore
     *
     * Example: "groups.items.prev"
     */
    public ItemStack getItemCached(String path) {
        if (path == null || path.isBlank()) return new ItemStack(Material.STONE);

        return itemCache.computeIfAbsent(path, p -> {
            if (!cfg.isConfigurationSection(p)) {
                return new ItemStack(Material.STONE);
            }

            String matStr = cfg.getString(p + ".material", "STONE");
            ItemStack it = itemFromMaterialString(matStr, 1);

            ItemMeta meta = it.getItemMeta();
            String name = cfg.getString(p + ".name", " ");
            meta.displayName(parseTextCached(name));

            List<String> lore = cfg.getStringList(p + ".lore");
            if (lore != null && !lore.isEmpty()) {
                meta.lore(parseLoreCached(lore));
            }

            it.setItemMeta(meta);
            return it;
        }).clone();
    }

    /**
     * Same as getItemCached(), but with forced amount (1..64).
     */
    public ItemStack getItemCached(String path, int amount) {
        ItemStack it = getItemCached(path);
        it.setAmount(Math.max(1, Math.min(64, amount)));
        return it;
    }

    /**
     * Material string supports:
     * - "DIAMOND"
     * - "basehead-<base64>"
     */
    public ItemStack itemFromMaterialString(String matStr, int amount) {
        String s = (matStr == null ? "" : matStr.trim());
        if (s.isEmpty()) s = "STONE";

        if (s.regionMatches(true, 0, "basehead-", 0, "basehead-".length())) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD, Math.max(1, amount));
            String b64 = s.substring("basehead-".length()).trim();
            if (!b64.isEmpty()) {
                SkullUtil.applyBase64(head, b64);
            }
            return head;
        }

        Material mat;
        try {
            mat = Material.valueOf(s.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            mat = Material.STONE;
        }
        return new ItemStack(mat, Math.max(1, amount));
    }
}