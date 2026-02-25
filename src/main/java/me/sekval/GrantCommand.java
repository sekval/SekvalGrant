package me.sekval;

import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.List;

public class GrantCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public GrantCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (!(sender instanceof Player player)) return true;
        if (args.length != 2) return false;

        Player target = Bukkit.getPlayer(args[0]);
        String groupName = args[1].toLowerCase();

        if (target == null) {
            player.sendMessage("§cИгрок не найден.");
            return true;
        }

        Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
        if (group == null) {
            player.sendMessage("§cТакой группы нет в LuckPerms.");
            return true;
        }

        int tokens = plugin.getTokenManager()
                .getTokens(player.getUniqueId(), groupName);

        if (tokens <= 0) {
            player.sendMessage("§cУ тебя нет токена.");
            return true;
        }

        User targetUser = plugin.getLuckPerms().getUserManager()
                .loadUser(target.getUniqueId()).join();

        List<String> priority = plugin.getGroupPriority();

        int newIndex = priority.indexOf(groupName);
        int currentIndex = -1;

        for (String g : priority) {
            if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                    .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                currentIndex = priority.indexOf(g);
            }
        }

        if (newIndex == -1) {
            player.sendMessage("§cГруппа не указана в config.yml.");
            return true;
        }

        if (newIndex <= currentIndex) {
            player.sendMessage("§cНельзя выдать группу ниже или равную текущей.");
            return true;
        }

        // Удаляем все группы из списка приоритетов
        priority.forEach(g ->
                targetUser.data().remove(InheritanceNode.builder(g).build())
        );

        // Добавляем новую
        targetUser.data().add(InheritanceNode.builder(groupName).build());

        plugin.getLuckPerms().getUserManager().saveUser(targetUser);

        // Уменьшаем токен если не infinite
        if (!plugin.getConfig()
                .getBoolean("token-settings.infinite-tokens")) {

            plugin.getTokenManager()
                    .removeToken(player.getUniqueId(), groupName, 1);
        }

        Bukkit.broadcastMessage("§a" + target.getName()
                + " получил " + groupName + " от " + player.getName());

        if (!priority.contains(groupName)) {
            player.sendMessage(plugin.getLang().get("group-not-in-config"));
            return true;
        }

        return true;
    }
}