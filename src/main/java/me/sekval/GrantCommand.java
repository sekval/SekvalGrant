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



        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        //grant
        if (args.length == 0) {

            if (!player.hasPermission("sekvalgrant.menu")) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            new GrantMenu(plugin).openGroupMenu(player, 1);
            return true;
        }
        // /grant menu
        if (args.length == 1 && args[0].equalsIgnoreCase("menu")) {

            if (!player.hasPermission("sekvalgrant.menu")) {
                player.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            new GrantMenu(plugin).openGroupMenu(player, 1);
            return true;
        }

        // /grant <player> <group>
        if (args.length != 2) return false;

        if (!player.hasPermission("sekvalgrant.grant")) {
            player.sendMessage(plugin.getLang().get("no-permission"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        String groupName = args[1].toLowerCase();

        if (target == null) {
            player.sendMessage(plugin.getLang().get("player-not-found"));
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

        int tokens = plugin.getTokenManager().getTokens(player.getUniqueId(), groupName);
        if (tokens <= 0) {
            player.sendMessage(plugin.getLang().get("no-token"));
            return true;
        }

        User targetUser = plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).join();

        int newIndex = priority.indexOf(groupName);
        int currentIndex = -1;

        for (String g : priority) {
            if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                    .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                currentIndex = priority.indexOf(g);
            }
        }

        if (newIndex <= currentIndex) {
            player.sendMessage(plugin.getLang().get("cannot-downgrade"));
            return true;
        }

        // удалить старые приоритетные
        priority.forEach(g -> targetUser.data().remove(InheritanceNode.builder(g).build()));
        // добавить новую
        targetUser.data().add(InheritanceNode.builder(groupName).build());

        plugin.getLuckPerms().getUserManager().saveUser(targetUser);

        if (!plugin.getConfig().getBoolean("token-settings.infinite-tokens")) {
            plugin.getTokenManager().removeToken(player.getUniqueId(), groupName, 1);
        }

        player.sendMessage(plugin.getLang().get("grant-success")
                .replace("{player}", target.getName())
                .replace("{group}", groupName)
                .replace("{giver}", player.getName()));

        target.sendMessage(plugin.getLang().get("you-received")
                .replace("{group}", groupName)
                .replace("{player}", player.getName()));

        return true;
    }
}