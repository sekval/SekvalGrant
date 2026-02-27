package me.sekval.gui;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.sekval.SekvalGrant;
import me.sekval.utils.ColorUtil;

public class GrantMenu {

    private final SekvalGrant plugin;

    private final NamespacedKey KEY_GROUP;
    private final NamespacedKey KEY_TARGET;

    private static final int INV_SIZE = 54;

    // Контент: 4 строки по 7 слотов (рамка по краям)
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_NEXT = 53;

    private final MiniMessage mm = MiniMessage.miniMessage();

    // ВАЖНО: парсим уже §-цвета (+ hex)
    private final LegacyComponentSerializer legacySection =
            LegacyComponentSerializer.builder()
                    .character('§')
                    .hexColors()
                    .build();

    // Поддержка legacy hex "&#RRGGBB"
    private static final Pattern AMP_HEX = Pattern.compile("(?i)&\\#([0-9a-f]{6})");

    public GrantMenu(SekvalGrant plugin) {
        this.plugin = plugin;
        this.KEY_GROUP = new NamespacedKey(plugin, "sg_group");
        this.KEY_TARGET = new NamespacedKey(plugin, "sg_target");
    }

    // ===================== PUBLIC API =====================

    public void openGroupMenu(Player player, int page) {
        List<String> groups = plugin.getGroupPriority();
        int totalPages = pages(groups.size(), CONTENT_SLOTS.length);
        page = clamp(page, 1, Math.max(1, totalPages));

        Component title = parseText(plugin.getConfig().getString(
                "gui.groups.title",
                "<gold>SekvalGrant</gold><dark_gray> | </dark_gray><white>Выбор привилегии</white>"
        ));

        Inventory inv = Bukkit.createInventory(
                new SgGuiHolder(GuiType.GROUPS, page, null),
                INV_SIZE,
                title
        );

        decorate(inv);
        placeNav(inv, page, totalPages, false);

        QueryOptions qo = getQueryOptions(player);

        int from = (page - 1) * CONTENT_SLOTS.length;
        int to = Math.min(from + CONTENT_SLOTS.length, groups.size());

        int idx = 0;
        for (int i = from; i < to; i++) {
            String groupName = groups.get(i);

            int tokens = plugin.getTokenManager().getTokens(player.getUniqueId(), groupName);

            Material mat = tokens > 0 ? Material.EMERALD : Material.GRAY_DYE;
            int stackAmount = Math.max(1, Math.min(64, tokens));
            ItemStack item = new ItemStack(mat, stackAmount);

            ItemMeta meta = item.getItemMeta();

            // Название — prefix группы (MiniMessage/legacy/hex)
            Component display = getGroupPrefixComponentOrName(groupName, qo);
            meta.displayName(display);

            // Lore
            List<Component> lore = new ArrayList<>();
            lore.add(parseText("<gray>Группа: </gray><white>" + escapeMini(groupName) + "</white>"));
            lore.add(parseText("<gray>Токенов: </gray><white>" + tokens + "</white>"));
            lore.add(Component.empty());
            lore.add(tokens > 0
                    ? parseText("<yellow>Нажми, чтобы выбрать игрока</yellow>")
                    : parseText("<red>Нет токенов</red>"));
            meta.lore(lore);

            // Важно: реальная группа хранится в PDC (потому что displayName теперь prefix)
            meta.getPersistentDataContainer().set(KEY_GROUP, PersistentDataType.STRING, groupName);

            item.setItemMeta(meta);
            inv.setItem(CONTENT_SLOTS[idx++], item);
        }

        player.openInventory(inv);
    }

    public void openPlayerMenu(Player giver, String groupName, int page) {

        List<Player> players = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.equals(giver)) players.add(p);
        }

        int totalPages = pages(players.size(), CONTENT_SLOTS.length);
        page = clamp(page, 1, Math.max(1, totalPages));

        Component title = parseText(plugin.getConfig().getString(
                "gui.players.title",
                "<gold>SekvalGrant</gold><dark_gray> | </dark_gray><white>Выбор игрока</white>"
        ));

        Inventory inv = Bukkit.createInventory(
                new SgGuiHolder(GuiType.PLAYERS, page, groupName),
                INV_SIZE,
                title
        );

        decorate(inv);
        placeNav(inv, page, totalPages, true);

        int from = (page - 1) * CONTENT_SLOTS.length;
        int to = Math.min(from + CONTENT_SLOTS.length, players.size());

        int idx = 0;
        for (int i = from; i < to; i++) {
            Player target = players.get(i);

            ItemStack head = new ItemStack(Material.PLAYER_HEAD, 1);
            var meta = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();

            meta.setOwningPlayer(target);
            meta.displayName(parseText("<yellow>" + escapeMini(target.getName()) + "</yellow>"));

            List<Component> lore = new ArrayList<>();
            lore.add(parseText("<gray>Выдать: </gray><green>" + escapeMini(groupName) + "</green>"));
            meta.lore(lore);

            meta.getPersistentDataContainer().set(KEY_TARGET, PersistentDataType.STRING, target.getName());

            head.setItemMeta(meta);
            inv.setItem(CONTENT_SLOTS[idx++], head);
        }

        giver.openInventory(inv);
    }

    // ===================== TEXT HELPERS =====================

    private Component parseText(String text) {
        if (text == null) return Component.empty();

        // MiniMessage путь (если реально используются теги)
        if (looksLikeMiniMessage(text)) {
            return mm.deserialize(text);
        }

        // Legacy путь: &#RRGGBB + &a -> всё в §..., потом legacySection
        String s = ampHexToSection(text);                 // &# -> §x...
        s = ChatColor.translateAlternateColorCodes('&', s); // & -> §
        return legacySection.deserialize(s);
    }

    private boolean looksLikeMiniMessage(String s) {
        // эвристика: есть теги <...>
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
        // чтобы имена/группы не ломали MiniMessage
        return s.replace("<", "\\<").replace(">", "\\>");
    }

    // ===================== LUCKPERMS PREFIX =====================

    private QueryOptions getQueryOptions(Player player) {
        User u = plugin.getLuckPerms().getPlayerAdapter(Player.class).getUser(player);
        return u.getQueryOptions();
    }

    private Component getGroupPrefixComponentOrName(String groupName, QueryOptions qo) {
        Group g = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
        if (g == null) return parseText("<green>" + escapeMini(groupName) + "</green>");

        String prefix = g.getCachedData().getMetaData(qo).getPrefix();

        if (prefix == null || prefix.isBlank()) {
            return parseText("<green>" + escapeMini(groupName) + "</green>");
        }

        // prefix может быть:
        //  - MiniMessage: "<gradient:#ff0000:#00ff00>[VIP]</gradient>"
        //  - legacy: "&a[VIP]" / "&#ff55ff[VIP]" / "§a[VIP]"
        return parseText(prefix);
    }

    // ===================== GUI DECORATION / NAV =====================

    private void decorate(Inventory inv) {
        Material frameMat = Material.valueOf(plugin.getConfig().getString("gui.frame.material", "BLACK_STAINED_GLASS_PANE"));
        String frameName = plugin.getConfig().getString("gui.frame.name", " ");

        ItemStack frame = new ItemStack(frameMat, 1);
        ItemMeta fm = frame.getItemMeta();
        fm.displayName(parseText(frameName));
        frame.setItemMeta(fm);

        // верхняя и нижняя строки
        for (int i = 0; i < 9; i++) inv.setItem(i, frame);
        for (int i = 45; i < 54; i++) inv.setItem(i, frame);

        // боковые рамки
        for (int r = 1; r <= 4; r++) {
            inv.setItem(r * 9, frame);
            inv.setItem(r * 9 + 8, frame);
        }
    }

    private void placeNav(Inventory inv, int page, int totalPages, boolean showBack) {
        if (page > 1) inv.setItem(SLOT_PREV, button("gui.buttons.prev"));
        if (page < totalPages) inv.setItem(SLOT_NEXT, button("gui.buttons.next"));
        if (showBack) inv.setItem(SLOT_BACK, button("gui.buttons.back"));
    }

    private ItemStack button(String basePath) {
        Material mat = Material.valueOf(plugin.getConfig().getString(basePath + ".material", "ARROW"));
        String name = plugin.getConfig().getString(basePath + ".name", "<yellow>Button</yellow>");

        ItemStack it = new ItemStack(mat, 1);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(parseText(name));
        it.setItemMeta(meta);
        return it;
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