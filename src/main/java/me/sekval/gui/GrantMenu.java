package me.sekval.gui;

import me.sekval.SekvalGrant;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GrantMenu {

    private final SekvalGrant plugin;

    private final NamespacedKey KEY_GROUP;
    private final NamespacedKey KEY_TARGET;

    private static final int DEFAULT_INV_SIZE = 54;

    // Для динамических строк (с токенами/именами) — без кэша,
    // чтобы не раздувать кеш тысячами уникальных строк.
    private final MiniMessage mm = MiniMessage.miniMessage();

    private final LegacyComponentSerializer legacySection =
            LegacyComponentSerializer.builder()
                    .character('§')
                    .hexColors()
                    .build();

    private static final Pattern AMP_HEX = Pattern.compile("(?i)&\\#([0-9a-f]{6})");

    public GrantMenu(SekvalGrant plugin) {
        this.plugin = plugin;
        this.KEY_GROUP = new NamespacedKey(plugin, "sg_group");
        this.KEY_TARGET = new NamespacedKey(plugin, "sg_target");
    }

    // ===================== PUBLIC API =====================

    public void openGroupMenu(Player player, int page) {
        List<String> groups = plugin.getGroupPriority();
        int[] contentSlots = getSlots("groups.content-slots");
        int totalPages = pages(groups.size(), contentSlots.length);
        page = clamp(page, 1, Math.max(1, totalPages));

        String titleRaw = plugin.getGui().get().getString(
                "groups.title",
                plugin.getConfig().getString("gui.groups.title", "§6SekvalGrant §8| §fВыбор привилегии")
        );

        // title — статичный из конфига, можно кэшировать
        Component title = plugin.getGui().parseTextCached(titleRaw);

        int size = plugin.getGui().get().getInt("groups.size", DEFAULT_INV_SIZE);

        Inventory inv = Bukkit.createInventory(
                new SgGuiHolder(GuiType.GROUPS, page, null),
                size,
                title
        );

        decorate(inv, "groups");
        placeNav(inv, "groups", page, totalPages, false);

        QueryOptions qo = getQueryOptions(player);

        int from = (page - 1) * contentSlots.length;
        int to = Math.min(from + contentSlots.length, groups.size());

        int idx = 0;
        var allTokens = plugin.getTokenManager().getAllTokens(player.getUniqueId());
        for (int i = from; i < to; i++) {
            String groupName = groups.get(i);
            int tokens = allTokens.isEmpty()
                    ? plugin.getTokenManager().getTokens(player.getUniqueId(), groupName)
                    : allTokens.getOrDefault(groupName, 0);

            String matHas = plugin.getGui().get().getString("groups.dynamic.group-item.material-has", "EMERALD");
            String matEmpty = plugin.getGui().get().getString("groups.dynamic.group-item.material-empty", "GRAY_DYE");

            Material mat = safeMaterial(tokens > 0 ? matHas : matEmpty, Material.GRAY_DYE);

            int stackAmount = Math.max(1, Math.min(64, tokens));
            ItemStack item = new ItemStack(mat, stackAmount);

            ItemMeta meta = item.getItemMeta();

            Component prefix = getGroupPrefixComponentOrName(groupName, qo);

            String nameTpl = plugin.getGui().get().getString("groups.dynamic.group-item.name", "{group_prefix}");
            String hint = tokens > 0 ? "§eНажми, чтобы выбрать игрока" : "§cНет токенов";

            // динамика — парсим без кэша
            meta.displayName(parseTextDynamic(applyVars(nameTpl, groupName, null, tokens, prefix)
                    .replace("{hint}", hint)));

            List<String> loreTpl = plugin.getGui().get().getStringList("groups.dynamic.group-item.lore");
            if (loreTpl == null || loreTpl.isEmpty()) {
                loreTpl = List.of("§7Группа: §f{group}", "§7Токенов: §f{tokens}", "", "{hint}");
            }
            List<Component> lore = new ArrayList<>(loreTpl.size());
            for (String line : loreTpl) {
                lore.add(parseTextDynamic(applyVars(line, groupName, null, tokens, prefix).replace("{hint}", hint)));
            }
            meta.lore(lore);

            // реальная группа хранится в PDC
            meta.getPersistentDataContainer().set(KEY_GROUP, PersistentDataType.STRING, groupName);

            item.setItemMeta(meta);
            inv.setItem(contentSlots[idx++], item);
        }

        player.openInventory(inv);
    }

    public void openPlayerMenu(Player giver, String groupName, int page) {

        List<Player> players = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.equals(giver)) continue;

            // ВАЖНО: используем кэш (быстро, без дерганья storage)
            if (!plugin.getTokenManager().isGiftsEnabledCached(p.getUniqueId())) continue;

            players.add(p);
        }

        int[] contentSlots = getSlots("players.content-slots");
        int totalPages = pages(players.size(), contentSlots.length);
        page = clamp(page, 1, Math.max(1, totalPages));

        String titleRaw = plugin.getGui().get().getString(
                "players.title",
                plugin.getConfig().getString("gui.players.title", "§6SekvalGrant §8| §fВыбор игрока")
        );

        // title — статичный из конфига, можно кэшировать
        Component title = plugin.getGui().parseTextCached(titleRaw);

        int size = plugin.getGui().get().getInt("players.size", DEFAULT_INV_SIZE);

        Inventory inv = Bukkit.createInventory(
                new SgGuiHolder(GuiType.PLAYERS, page, groupName),
                size,
                title
        );

        decorate(inv, "players");
        placeNav(inv, "players", page, totalPages, true);

        int from = (page - 1) * contentSlots.length;
        int to = Math.min(from + contentSlots.length, players.size());

        int idx = 0;
        for (int i = from; i < to; i++) {
            Player target = players.get(i);

            // Динамический предмет (голова игрока) — не кэшируем целиком
            String matStr = plugin.getGui().get().getString("players.dynamic.player-item.material", "PLAYER_HEAD");

            ItemStack head;
            if (matStr != null && matStr.startsWith("basehead-")) {
                head = plugin.getGui().itemFromMaterialString(matStr, 1);
            } else {
                head = new ItemStack(safeMaterial(matStr, Material.PLAYER_HEAD), 1);
            }

            ItemMeta meta = head.getItemMeta();
            if (meta instanceof org.bukkit.inventory.meta.SkullMeta sm) {
                sm.setOwningPlayer(target);
                meta = sm;
            }

            String nameTpl = plugin.getGui().get().getString("players.dynamic.player-item.name", "§e{player}");

            meta.displayName(parseTextDynamic(nameTpl
                    .replace("{player}", escapeMini(target.getName()))
                    .replace("{group}", escapeMini(groupName))));

            List<String> loreTpl = plugin.getGui().get().getStringList("players.dynamic.player-item.lore");
            if (loreTpl != null && !loreTpl.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreTpl.size());
                for (String line : loreTpl) {
                    lore.add(parseTextDynamic(line
                            .replace("{player}", escapeMini(target.getName()))
                            .replace("{group}", escapeMini(groupName))));
                }
                meta.lore(lore);
            }

            meta.getPersistentDataContainer().set(KEY_TARGET, PersistentDataType.STRING, target.getName());

            head.setItemMeta(meta);
            inv.setItem(contentSlots[idx++], head);
        }

        giver.openInventory(inv);
    }

    // ===================== TEXT HELPERS =====================

    private Component parseTextDynamic(String text) {
        if (text == null) return Component.empty();

        // MiniMessage
        if (looksLikeMiniMessage(text)) {
            return mm.deserialize(text);
        }

        // Legacy: &#RRGGBB + &a -> всё в §..., потом legacySection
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
        return s == null ? "" : s.replace("<", "\\<").replace(">", "\\>");
    }

    // ===================== LUCKPERMS PREFIX =====================

    private QueryOptions getQueryOptions(Player player) {
        User u = plugin.getLuckPerms().getPlayerAdapter(Player.class).getUser(player);
        return u.getQueryOptions();
    }

    private Component getGroupPrefixComponentOrName(String groupName, QueryOptions qo) {
        Group g = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
        if (g == null) return parseTextDynamic("<green>" + escapeMini(groupName) + "</green>");

        String prefix = g.getCachedData().getMetaData(qo).getPrefix();

        if (prefix == null || prefix.isBlank()) {
            return parseTextDynamic("<green>" + escapeMini(groupName) + "</green>");
        }

        // prefix может быть MiniMessage или legacy
        return parseTextDynamic(prefix);
    }

    // ===================== GUI DECORATION / NAV =====================

    private void decorate(Inventory inv, String menuPath) {
        var gui = plugin.getGui().get();

        // frame item кэшируем через GuiConfigManager (material/name/lore)
        ItemStack frame = plugin.getGui().getItemCached(menuPath + ".items.frame", 1);

        // slots list остаётся настраиваемым как раньше
        List<Integer> slots = gui.getIntegerList(menuPath + ".items.frame.slots");
        if (slots == null || slots.isEmpty()) {
            // fallback classic frame
            for (int i = 0; i < 9; i++) inv.setItem(i, frame);
            for (int i = inv.getSize() - 9; i < inv.getSize(); i++) inv.setItem(i, frame);
            return;
        }

        for (Integer s : slots) {
            if (s != null && s >= 0 && s < inv.getSize()) inv.setItem(s, frame);
        }
    }

    private void placeNav(Inventory inv, String menuPath, int page, int totalPages, boolean showBack) {
        if (page > 1) placeButton(inv, menuPath + ".items.prev");
        if (page < totalPages) placeButton(inv, menuPath + ".items.next");
        if (showBack) placeButton(inv, menuPath + ".items.back");
    }

    private void placeButton(Inventory inv, String path) {
        var gui = plugin.getGui().get();
        if (!gui.isConfigurationSection(path)) return;

        int slot = gui.getInt(path + ".slot", -1);
        if (slot < 0 || slot >= inv.getSize()) return;

        // button item кэшируем (material/name/lore)
        ItemStack it = plugin.getGui().getItemCached(path, 1);
        inv.setItem(slot, it);
    }

    private int[] getSlots(String path) {
        List<Integer> list = plugin.getGui().get().getIntegerList(path);
        if (list == null || list.isEmpty()) {
            return new int[]{10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};
        }
        int[] out = new int[list.size()];
        for (int i = 0; i < list.size(); i++) out[i] = list.get(i);
        return out;
    }

    private String applyVars(String text, String group, String player, int tokens, Component groupPrefix) {
        if (text == null) return "";
        String prefixLegacy = legacySection.serialize(groupPrefix == null ? Component.empty() : groupPrefix);
        return text
                .replace("{group}", escapeMini(group))
                .replace("{player}", escapeMini(player))
                .replace("{tokens}", String.valueOf(tokens))
                .replace("{group_prefix}", prefixLegacy);
    }

    private Material safeMaterial(String name, Material fallback) {
        if (name == null || name.isBlank()) return fallback;
        try {
            return Material.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    // ===================== MATH =====================

    private static int pages(int totalItems, int perPage) {
        if (totalItems <= 0) return 1;
        return (totalItems + perPage - 1) / perPage;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}