package me.sekval;

import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class GrantMenuListener implements Listener {

    private final SekvalGrant plugin;

    private final NamespacedKey KEY_GROUP;
    private final NamespacedKey KEY_TARGET;

    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_NEXT = 53;

    public GrantMenuListener(SekvalGrant plugin) {
        this.plugin = plugin;
        this.KEY_GROUP = new NamespacedKey(plugin, "sg_group");
        this.KEY_TARGET = new NamespacedKey(plugin, "sg_target");
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        // Важно: мы используем Holder, а не title, иначе ломается локализация/цвета/мини
        if (!(e.getInventory().getHolder() instanceof SgGuiHolder holder)) return;

        // кликнули по инвентарю игрока снизу — не трогаем
        if (e.getRawSlot() >= e.getInventory().getSize()) return;

        e.setCancelled(true);

        ItemStack item = e.getCurrentItem();
        if (item == null || !item.hasItemMeta()) return;

        int slot = e.getRawSlot();
        GrantMenu menu = new GrantMenu(plugin);

        // ========== NAV ==========
        if (slot == SLOT_PREV) {
            if (holder.getType() == GuiType.GROUPS) {
                menu.openGroupMenu(player, holder.getPage() - 1);
                return;
            }
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openPlayerMenu(player, holder.getGroup(), holder.getPage() - 1);
                return;
            }
        }

        if (slot == SLOT_NEXT) {
            if (holder.getType() == GuiType.GROUPS) {
                menu.openGroupMenu(player, holder.getPage() + 1);
                return;
            }
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openPlayerMenu(player, holder.getGroup(), holder.getPage() + 1);
                return;
            }
        }

        if (slot == SLOT_BACK) {
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openGroupMenu(player, 1);
                return;
            }
        }

        // ========== GROUPS MENU ==========
        if (holder.getType() == GuiType.GROUPS) {

            String groupName = item.getItemMeta().getPersistentDataContainer()
                    .get(KEY_GROUP, PersistentDataType.STRING);

            if (groupName == null || groupName.isBlank()) return;

            int tokens = plugin.getTokenManager().getTokens(player.getUniqueId(), groupName);
            if (tokens <= 0) {
                player.sendMessage(plugin.getLang().get("no-token"));
                return;
            }

            menu.openPlayerMenu(player, groupName, 1);
            return;
        }

        // ========== PLAYERS MENU ==========
        if (holder.getType() == GuiType.PLAYERS) {

            String groupName = holder.getGroup();

            String targetName = item.getItemMeta().getPersistentDataContainer()
                    .get(KEY_TARGET, PersistentDataType.STRING);

            if (targetName == null || targetName.isBlank()) return;

            Player target = Bukkit.getPlayerExact(targetName);
            if (target == null) {
                player.sendMessage(plugin.getLang().get("player-not-found"));
                return;
            }

            int tokens = plugin.getTokenManager().getTokens(player.getUniqueId(), groupName);
            if (tokens <= 0) {
                player.sendMessage(plugin.getLang().get("no-token"));
                return;
            }

            List<String> priority = plugin.getGroupPriority();
            int newIndex = priority.indexOf(groupName);
            if (newIndex == -1) {
                player.sendMessage(plugin.getLang().get("group-not-in-config"));
                return;
            }

            // Загружаем LP юзера цели
            User targetUser = plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).join();

            int currentIndex = -1;
            for (String g : priority) {
                if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                        .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                    currentIndex = priority.indexOf(g);
                }
            }

            if (newIndex <= currentIndex) {
                player.sendMessage(plugin.getLang().get("cannot-downgrade"));
                return;
            }

            // Удаляем старые группы из приоритетного списка
            priority.forEach(g ->
                    targetUser.data().remove(InheritanceNode.builder(g).build())
            );

            // Добавляем новую
            targetUser.data().add(InheritanceNode.builder(groupName).build());

            plugin.getLuckPerms().getUserManager().saveUser(targetUser);

            // Списываем токен (если не бесконечные)
            if (!plugin.getConfig().getBoolean("token-settings.infinite-tokens")) {
                plugin.getTokenManager().removeToken(player.getUniqueId(), groupName, 1);
            }

            // Сообщения
            player.sendMessage(plugin.getLang().get("grant-success")
                    .replace("{player}", target.getName())
                    .replace("{group}", groupName)
                    .replace("{giver}", player.getName()));

            // Добавь в lang (если ещё нет):
            // you-received: "§aТы получил {group} от {player}"
            target.sendMessage(plugin.getLang().get("you-received")
                    .replace("{group}", groupName)
                    .replace("{player}", player.getName()));

            player.closeInventory();
        }
    }
}