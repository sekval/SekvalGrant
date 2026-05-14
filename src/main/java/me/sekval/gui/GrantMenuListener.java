package me.sekval.gui;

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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import me.sekval.SekvalGrant;

public class GrantMenuListener implements Listener {

    private final SekvalGrant plugin;

    private final NamespacedKey KEY_GROUP;
    private final NamespacedKey KEY_TARGET;

    // Анти-спам: не даём кликами заспамить выдачу (и случайно "дюпнуть" токены).
    // Ключ: UUID выдающего, значение: timestamp последнего клика
    private final Map<java.util.UUID, Long> clickCooldown = new HashMap<>();

    public GrantMenuListener(SekvalGrant plugin) {
        this.plugin = plugin;
        this.KEY_GROUP = new NamespacedKey(plugin, "sg_group");
        this.KEY_TARGET = new NamespacedKey(plugin, "sg_target");
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {

        if (!(e.getWhoClicked() instanceof Player player)) return;

        // Важно: мы используем Holder, а не title, иначе ломается локализация/цвета/mini
        if (!(e.getInventory().getHolder() instanceof SgGuiHolder holder)) return;

        // кликнули по инвентарю игрока снизу — не трогаем
        if (e.getRawSlot() >= e.getInventory().getSize()) return;

        e.setCancelled(true);

        ItemStack item = e.getCurrentItem();
        if (item == null || !item.hasItemMeta()) return;

        int slot = e.getRawSlot();
        GrantMenu menu = new GrantMenu(plugin);

        int prevSlot = plugin.getGui().get().getInt((holder.getType() == GuiType.GROUPS ? "groups" : "players") + ".items.prev.slot", 45);
        int nextSlot = plugin.getGui().get().getInt((holder.getType() == GuiType.GROUPS ? "groups" : "players") + ".items.next.slot", 53);
        int backSlot = plugin.getGui().get().getInt((holder.getType() == GuiType.GROUPS ? "groups" : "players") + ".items.back.slot", 49);

        // ========== NAV ==========
        if (slot == prevSlot) {
            if (holder.getType() == GuiType.GROUPS) {
                menu.openGroupMenu(player, holder.getPage() - 1);
                return;
            }
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openPlayerMenu(player, holder.getGroup(), holder.getPage() - 1);
                return;
            }
        }

        if (slot == nextSlot) {
            if (holder.getType() == GuiType.GROUPS) {
                menu.openGroupMenu(player, holder.getPage() + 1);
                return;
            }
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openPlayerMenu(player, holder.getGroup(), holder.getPage() + 1);
                return;
            }
        }

        if (slot == backSlot) {
            if (holder.getType() == GuiType.PLAYERS) {
                menu.openGroupMenu(player, 1);
                return;
            }
        }

        // ========== GROUPS MENU ==========
        // Тут выбираем группу, после чего открываем меню игроков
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
        // Тут выбираем игрока, кому будет выдана группа за токен
        if (holder.getType() != GuiType.PLAYERS) return;

        // Анти-спам кликов (0.5 сек)
        long now = System.currentTimeMillis();
        long last = clickCooldown.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < 500) return;
        clickCooldown.put(player.getUniqueId(), now);

        String groupName = holder.getGroup();

        String targetName = item.getItemMeta().getPersistentDataContainer()
                .get(KEY_TARGET, PersistentDataType.STRING);

        if (targetName == null || targetName.isBlank()) return;

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            player.sendMessage(plugin.getLang().get("player-not-found"));
            return;
        }

        if (!plugin.getTokenManager().isGiftsEnabled(target.getUniqueId())) {
            player.sendMessage(plugin.getLang().get("target-toggle-off"));
            return;
        }

        // Проверяем токены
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

        boolean infinite = plugin.getConfig().getBoolean("token-settings.infinite-tokens");

        // Если infinite=false — сразу атомарно списываем токен, чтобы не было "дюпа"
        boolean reserved = false;
        if (!infinite) {
            reserved = plugin.getTokenManager().takeToken(player.getUniqueId(), groupName, 1);
            if (!reserved) {
                player.sendMessage(plugin.getLang().get("no-token"));
                return;
            }
        }

        boolean finalReserved = reserved;

        // Загружаем LP юзера цели async (без .join())
        CompletableFuture<User> fut = plugin.getLuckPerms()
                .getUserManager()
                .loadUser(target.getUniqueId());

        fut.whenComplete((targetUser, throwable) -> {

            if (throwable != null || targetUser == null) {
                // ошибка LP → refund
                if (finalReserved) plugin.getTokenManager().addToken(player.getUniqueId(), groupName, 1);
                plugin.runSync(() -> player.sendMessage("§cОшибка LuckPerms при загрузке игрока."));
                return;
            }

            int currentIndex = -1;
            for (String g : priority) {
                if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                        .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                    currentIndex = priority.indexOf(g);
                }
            }

            if (newIndex <= currentIndex) {
                // нельзя даунгрейд/равное → refund
                if (finalReserved) plugin.getTokenManager().addToken(player.getUniqueId(), groupName, 1);
                plugin.runSync(() -> player.sendMessage(plugin.getLang().get("cannot-downgrade")));
                return;
            }

            // Удаляем старые группы из приоритетного списка
            priority.forEach(g ->
                    targetUser.data().remove(InheritanceNode.builder(g).build())
            );

            // Добавляем новую
            targetUser.data().add(InheritanceNode.builder(groupName).build());

            // Сохраняем в LP
            plugin.getLuckPerms().getUserManager().saveUser(targetUser);

            // Статистика (сколько раз дарили)
            plugin.getTokenManager().addGrantSize(player.getUniqueId(), groupName, 1);

            // Лог
            plugin.logGrant(player.getName(), target.getName(), groupName, "GUI");

            // Сообщения (только main thread)
            plugin.runSync(() -> {
                player.sendMessage(plugin.getLang().get("grant-success")
                        .replace("{player}", target.getName())
                        .replace("{group}", groupName)
                        .replace("{giver}", player.getName()));

                target.sendMessage(plugin.getLang().get("you-received")
                        .replace("{group}", groupName)
                        .replace("{player}", player.getName()));

                player.closeInventory();
            });
        });
    }
}