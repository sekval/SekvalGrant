package me.sekval;

import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.List;

public class TokenCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public TokenCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        // ================= token me =================
        if (args.length == 1 && args[0].equalsIgnoreCase("me")) {

            if (!sender.hasPermission("sekvalgrant.token.me")) {
                sender.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            if (!(sender instanceof Player player)) return true;

            sender.sendMessage(plugin.getLang().get("token-balance-header"));

            for (String g : plugin.getGroupPriority()) {
                int amount = plugin.getTokenManager()
                        .getTokens(player.getUniqueId(), g);

                sender.sendMessage("§7" + g + ": §f" + amount);
            }
            return true;
        }

        // ================= token give =================
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {

            if (!sender.hasPermission("sekvalgrant.token.give")) {
                sender.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            String groupName = args[2].toLowerCase();

            if (target == null) {
                sender.sendMessage(plugin.getLang().get("player-not-found"));
                return true;
            }

            Group group = plugin.getLuckPerms()
                    .getGroupManager().getGroup(groupName);

            if (group == null) {
                sender.sendMessage(plugin.getLang().get("group-not-found"));
                return true;
            }

            plugin.getTokenManager()
                    .addToken(target.getUniqueId(), groupName, 1);

            sender.sendMessage(plugin.getLang().get("token-given")
                    .replace("{player}", target.getName())
                    .replace("{group}", groupName));

            return true;
        }

        // ================= token auto =================
        if (args.length == 3 && args[0].equalsIgnoreCase("auto")) {

            if (!sender.hasPermission("sekvalgrant.token.auto")) {
                sender.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            String groupName = args[2].toLowerCase();

            if (target == null) {
                sender.sendMessage(plugin.getLang().get("player-not-found"));
                return true;
            }

            Group group = plugin.getLuckPerms()
                    .getGroupManager().getGroup(groupName);

            if (group == null) {
                sender.sendMessage(plugin.getLang().get("group-not-found"));
                return true;
            }

            List<String> priority = plugin.getGroupPriority();

            if (!priority.contains(groupName)) {
                sender.sendMessage(plugin.getLang().get("group-not-in-config"));
                return true;
            }

            User targetUser = plugin.getLuckPerms()
                    .getUserManager()
                    .loadUser(target.getUniqueId()).join();

            int newIndex = priority.indexOf(groupName);
            int currentIndex = -1;

            for (String g : priority) {
                if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                        .stream()
                        .anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                    currentIndex = priority.indexOf(g);
                }
            }

            // 1️⃣ Новая группа выше → выдаём напрямую
            if (newIndex > currentIndex) {

                priority.forEach(g ->
                        targetUser.data().remove(
                                InheritanceNode.builder(g).build()
                        )
                );

                targetUser.data().add(
                        InheritanceNode.builder(groupName).build()
                );

                plugin.getLuckPerms()
                        .getUserManager()
                        .saveUser(targetUser);

                sender.sendMessage(plugin.getLang().get("group-auto-upgraded"));
                return true;
            }

            // 2️⃣ Такая же группа → токен
            if (newIndex == currentIndex) {

                plugin.getTokenManager()
                        .addToken(target.getUniqueId(), groupName, 1);

                sender.sendMessage(plugin.getLang().get("group-auto-token-equal"));
                return true;
            }

            // 3️⃣ Новая ниже → токен
            if (newIndex < currentIndex) {

                plugin.getTokenManager()
                        .addToken(target.getUniqueId(), groupName, 1);

                sender.sendMessage(plugin.getLang().get("group-auto-token-lower"));
                return true;
            }
        }

        return false;
    }
}