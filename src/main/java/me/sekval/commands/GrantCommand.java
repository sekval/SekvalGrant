package me.sekval.commands;

import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import me.sekval.gui.GrantMenu;
import me.sekval.SekvalGrant;

public class GrantCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public GrantCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        // /grant  -> открыть GUI
        if (args.length == 0) {

            if (!player.hasPermission("sekvalgrant.menu")) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            new GrantMenu(plugin).openGroupMenu(player, 1);
            return true;
        }

        // /grant menu -> открыть GUI
        if (args.length == 1 && args[0].equalsIgnoreCase("menu")) {

            if (!player.hasPermission("sekvalgrant.menu")) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            new GrantMenu(plugin).openGroupMenu(player, 1);
            return true;
        }

        // /grant me -> баланс токенов (для игроков)
        if (args.length == 1 && args[0].equalsIgnoreCase("me")) {

            if (!player.hasPermission("sekvalgrant.grant.me")) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            player.sendMessage(plugin.getLang().get("token-balance-header"));
            for (String g : plugin.getGroupPriority()) {
                int amount = plugin.getTokenManager().getTokens(player.getUniqueId(), g);
                player.sendMessage("§7" + g + ": §f" + amount);
            }
            return true;
        }

        // /grant toggle -> вкл/выкл получение подарков (алиас к /gant toggle)
        if (args.length >= 1 && args[0].equalsIgnoreCase("toggle")) {

            if (!(player.hasPermission("sekvalgrant.toggle") || player.hasPermission("sekvalgrant.grant.toggle"))) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            if (args.length != 1) {
                // не даём воспринимать toggle как ник
                player.sendMessage(plugin.getLang().get("usage-gant"));
                return true;
            }

            boolean enabled = plugin.getTokenManager().toggleGifts(player.getUniqueId());
            player.sendMessage(enabled
                    ? plugin.getLang().get("toggle-now-on")
                    : plugin.getLang().get("toggle-now-off"));
            return true;
        }

        // /grant <player> <group>
        if (args.length != 2) {
            player.sendMessage(plugin.getLang().get("usage-grant"));
            return true;
        }

        if (!player.hasPermission("sekvalgrant.grant")) {
            player.sendMessage(plugin.getLang().get("no-permission"));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        String groupName = args[1].toLowerCase();

        if (target == null) {
            player.sendMessage(plugin.getLang().get("player-not-found"));
            return true;
        }

        if (!plugin.getTokenManager().isGiftsEnabled(target.getUniqueId())) {
            player.sendMessage(plugin.getLang().get("target-toggle-off"));
            return true;
        }

        Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
        if (group == null) {
            player.sendMessage(plugin.getLang().get("group-not-found"));
            return true;
        }

        List<String> priority = plugin.getGroupPriority();
        if (!priority.contains(groupName)) {
            player.sendMessage(plugin.getLang().get("group-not-in-config"));
            return true;
        }

        // Требуем, чтобы токен был хотя бы 1 (даже если infinite=true, токен должен существовать)
        int tokens = plugin.getTokenManager().getTokens(player.getUniqueId(), groupName);
        if (tokens <= 0) {
            player.sendMessage(plugin.getLang().get("no-token"));
            return true;
        }

        boolean infinite = plugin.getConfig().getBoolean("token-settings.infinite-tokens");

        // Если infinite=false — сразу "резервируем" токен атомарно.
        // Если дальше что-то пойдёт не так — вернём обратно (refund).
        boolean reserved = false;
        if (!infinite) {
            reserved = plugin.getTokenManager().takeToken(player.getUniqueId(), groupName, 1);
            if (!reserved) {
                player.sendMessage(plugin.getLang().get("no-token"));
                return true;
            }
        }

        // ВАЖНО: НЕ используем .join() — грузим LuckPerms юзера async.
        CompletableFuture<User> fut = plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId());

        boolean finalReserved = reserved;
        fut.whenComplete((targetUser, throwable) -> {

            if (throwable != null || targetUser == null) {
                // Ошибка при загрузке юзера — возвращаем токен, если списали
                if (finalReserved) plugin.getTokenManager().addToken(player.getUniqueId(), groupName, 1);

                plugin.runSync(() -> player.sendMessage("§cОшибка LuckPerms при загрузке игрока."));
                return;
            }

            int newIndex = priority.indexOf(groupName);
            int currentIndex = -1;

            for (String g : priority) {
                if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                        .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                    currentIndex = priority.indexOf(g);
                }
            }

            // Нельзя выдавать группу ниже или равную текущей.
            if (newIndex <= currentIndex) {

                // Refund если токен был списан
                if (finalReserved) plugin.getTokenManager().addToken(player.getUniqueId(), groupName, 1);

                plugin.runSync(() -> player.sendMessage(plugin.getLang().get("cannot-downgrade")));
                return;
            }

            // Удаляем старые группы из списка приоритетов
            priority.forEach(g ->
                    targetUser.data().remove(InheritanceNode.builder(g).build())
            );

            // Добавляем новую
            targetUser.data().add(InheritanceNode.builder(groupName).build());

            // Сохраняем в LuckPerms (async)
            plugin.getLuckPerms().getUserManager().saveUser(targetUser);

            // Статистика (сколько раз дарили)
            plugin.getTokenManager().addGrantSize(player.getUniqueId(), groupName, 1);

            // Лог в консоль
            plugin.logGrant(player.getName(), target.getName(), groupName, "COMMAND");

            // Сообщения игрокам — только в основном потоке
            plugin.runSync(() -> {
                player.sendMessage(plugin.getLang().get("grant-success")
                        .replace("{player}", target.getName())
                        .replace("{group}", groupName)
                        .replace("{giver}", player.getName()));

                target.sendMessage(plugin.getLang().get("you-received")
                        .replace("{group}", groupName)
                        .replace("{player}", player.getName()));
            });
        });

        return true;
    }
}