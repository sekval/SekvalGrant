package me.sekval.commands;

import me.sekval.SekvalGrant;
import me.sekval.utils.TimeUtil;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Админская команда /token:
 *  - /token give <player> <group>
 *  - /token auto <player> <group>
 *  - /token temp <player> <group> [30d 2h 3m 1s]
 */
public class TokenCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public TokenCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        // ===== token give <player> <group> =====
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

            Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
            if (group == null) {
                sender.sendMessage(plugin.getLang().get("group-not-found"));
                return true;
            }

            plugin.getTokenManager().addToken(target.getUniqueId(), groupName, 1);

            sender.sendMessage(plugin.getLang().get("token-given")
                    .replace("{player}", target.getName())
                    .replace("{group}", groupName));

            return true;
        }

        // ===== token auto <player> <group> =====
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

            Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
            if (group == null) {
                sender.sendMessage(plugin.getLang().get("group-not-found"));
                return true;
            }

            List<String> priority = plugin.getGroupPriority();
            if (!priority.contains(groupName)) {
                sender.sendMessage(plugin.getLang().get("group-not-in-config"));
                return true;
            }

            // В auto: если новая группа выше — выдаём напрямую,
            // иначе (равна/ниже) — выдаём токен.
            plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).thenAccept(targetUser -> {

                int newIndex = priority.indexOf(groupName);
                int currentIndex = -1;

                for (String g : priority) {
                    if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                            .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                        currentIndex = priority.indexOf(g);
                    }
                }

                if (newIndex > currentIndex) {
                    // выдаём группу напрямую
                    for (String g : priority) {
                        targetUser.data().remove(InheritanceNode.builder(g).build());
                    }
                    targetUser.data().add(InheritanceNode.builder(groupName).build());
                    plugin.getLuckPerms().getUserManager().saveUser(targetUser);

                    plugin.runSync(() ->
                            sender.sendMessage(plugin.getLang().get("group-auto-upgraded"))
                    );
                } else if (newIndex == currentIndex) {
                    plugin.getTokenManager().addToken(target.getUniqueId(), groupName, 1);
                    plugin.runSync(() ->
                            sender.sendMessage(plugin.getLang().get("group-auto-token-equal"))
                    );
                } else {
                    plugin.getTokenManager().addToken(target.getUniqueId(), groupName, 1);
                    plugin.runSync(() ->
                            sender.sendMessage(plugin.getLang().get("group-auto-token-lower"))
                    );
                }
            });

            return true;
        }

        // ===== token temp <player> <group> [30d 2h 3m 1s] =====
        if (args.length >= 3 && args[0].equalsIgnoreCase("temp")) {

            if (!sender.hasPermission("sekvalgrant.token.temp")) {
                sender.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            String groupName = args[2].toLowerCase();

            if (target == null) {
                sender.sendMessage(plugin.getLang().get("player-not-found"));
                return true;
            }

            Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
            if (group == null) {
                sender.sendMessage(plugin.getLang().get("group-not-found"));
                return true;
            }

            if (!plugin.getGroupPriority().contains(groupName)) {
                sender.sendMessage(plugin.getLang().get("group-not-in-config"));
                return true;
            }

            long seconds;
            if (args.length == 3) {
                int days = plugin.getConfig().getInt("temp-group-settings.default-duration-days", 30);
                if (days <= 0) {
                    sender.sendMessage(plugin.getLang().get("config-invalid-days"));
                    return true;
                }
                seconds = days * 86400L;
            } else {
                ParseResult pr = parseDuration(args, 3);
                if (pr == null || pr.seconds <= 0) {
                    sender.sendMessage(plugin.getLang().get("duration-invalid"));
                    sender.sendMessage(plugin.getLang().get("temp-usage"));
                    return true;
                }
                seconds = pr.seconds;
            }

            final String durationText = TimeUtil.formatDurationLocalized(plugin.getLang(), seconds);

            plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).thenAccept(user -> {
                InheritanceNode node = InheritanceNode.builder(groupName)
                        .expiry(seconds, TimeUnit.SECONDS)
                        .build();

                user.data().add(node);
                plugin.getLuckPerms().getUserManager().saveUser(user);

                plugin.runSync(() ->
                        sender.sendMessage(plugin.getLang().get("token-temp-success")
                                .replace("{player}", target.getName())
                                .replace("{group}", groupName)
                                .replace("{duration}", durationText))
                );
            });

            return true;
        }


// ===== token set <player> <group> <amount> =====
if (args.length == 4 && args[0].equalsIgnoreCase("set")) {

    if (!sender.hasPermission("sekvalgrant.token.set")) {
        sender.sendMessage(plugin.getLang().get("no-permission"));
        return true;
    }

    var target = Bukkit.getOfflinePlayer(args[1]);
    if ((target == null) || (!target.isOnline() && !target.hasPlayedBefore())) {
        sender.sendMessage(plugin.getLang().get("player-not-found"));
        return true;
    }

    String groupName = args[2].toLowerCase();
    Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
    if (group == null) {
        sender.sendMessage(plugin.getLang().get("group-not-found"));
        return true;
    }

    int amount;
    try {
        amount = Integer.parseInt(args[3]);
    } catch (NumberFormatException e) {
        sender.sendMessage(plugin.getLang().get("invalid-number"));
        return true;
    }
    if (amount < 0) amount = 0;

    plugin.getTokenManager().setTokens(target.getUniqueId(), groupName, amount);

    sender.sendMessage(plugin.getLang().get("token-set")
            .replace("{player}", target.getName() == null ? args[1] : target.getName())
            .replace("{group}", groupName)
            .replace("{amount}", String.valueOf(amount)));

    return true;
}

// ===== token add <player> <group> <amount> =====
if (args.length == 4 && args[0].equalsIgnoreCase("add")) {

    if (!sender.hasPermission("sekvalgrant.token.add")) {
        sender.sendMessage(plugin.getLang().get("no-permission"));
        return true;
    }

    var target = Bukkit.getOfflinePlayer(args[1]);
    if ((target == null) || (!target.isOnline() && !target.hasPlayedBefore())) {
        sender.sendMessage(plugin.getLang().get("player-not-found"));
        return true;
    }

    String groupName = args[2].toLowerCase();
    Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
    if (group == null) {
        sender.sendMessage(plugin.getLang().get("group-not-found"));
        return true;
    }

    int amount;
    try {
        amount = Integer.parseInt(args[3]);
    } catch (NumberFormatException e) {
        sender.sendMessage(plugin.getLang().get("invalid-number"));
        return true;
    }
    if (amount <= 0) {
        sender.sendMessage(plugin.getLang().get("invalid-number"));
        return true;
    }

    plugin.getTokenManager().addToken(target.getUniqueId(), groupName, amount);

    sender.sendMessage(plugin.getLang().get("token-added")
            .replace("{player}", target.getName() == null ? args[1] : target.getName())
            .replace("{group}", groupName)
            .replace("{amount}", String.valueOf(amount)));

    return true;
}

// ===== token take <player> <group> <amount> =====
if (args.length == 4 && args[0].equalsIgnoreCase("take")) {

    if (!sender.hasPermission("sekvalgrant.token.take")) {
        sender.sendMessage(plugin.getLang().get("no-permission"));
        return true;
    }

    var target = Bukkit.getOfflinePlayer(args[1]);
    if ((target == null) || (!target.isOnline() && !target.hasPlayedBefore())) {
        sender.sendMessage(plugin.getLang().get("player-not-found"));
        return true;
    }

    String groupName = args[2].toLowerCase();
    Group group = plugin.getLuckPerms().getGroupManager().getGroup(groupName);
    if (group == null) {
        sender.sendMessage(plugin.getLang().get("group-not-found"));
        return true;
    }

    int amount;
    try {
        amount = Integer.parseInt(args[3]);
    } catch (NumberFormatException e) {
        sender.sendMessage(plugin.getLang().get("invalid-number"));
        return true;
    }
    if (amount <= 0) {
        sender.sendMessage(plugin.getLang().get("invalid-number"));
        return true;
    }

    boolean ok = plugin.getTokenManager().takeToken(target.getUniqueId(), groupName, amount);
    if (!ok) {
        sender.sendMessage(plugin.getLang().get("not-enough-tokens")
                .replace("{player}", target.getName() == null ? args[1] : target.getName())
                .replace("{group}", groupName));
        return true;
    }

    sender.sendMessage(plugin.getLang().get("token-taken")
            .replace("{player}", target.getName() == null ? args[1] : target.getName())
            .replace("{group}", groupName)
            .replace("{amount}", String.valueOf(amount)));

    return true;
}

        sender.sendMessage(plugin.getLang().get("usage-token"));
        return true;
    }

    // ===== time parser =====

    private static class ParseResult {
        final long seconds;
        ParseResult(long seconds) { this.seconds = seconds; }
    }

    /**
     * Парсит набор токенов времени из args начиная с startIndex.
     * Пример: 30d 2h 3m 1s
     */
    private ParseResult parseDuration(String[] args, int startIndex) {
        long totalSeconds = 0;

        for (int i = startIndex; i < args.length; i++) {
            String t = args[i].toLowerCase().trim();
            if (t.isEmpty()) continue;

            // формат: число + суффикс
            long value;
            char unit;

            try {
                unit = t.charAt(t.length() - 1);
                value = Long.parseLong(t.substring(0, t.length() - 1));
            } catch (Exception e) {
                return null;
            }

            if (value <= 0) return null;

            switch (unit) {
                case 'd' -> totalSeconds += value * 86400L;
                case 'h' -> totalSeconds += value * 3600L;
                case 'm' -> totalSeconds += value * 60L;
                case 's' -> totalSeconds += value;
                default -> {
                    return null;
                }
            }
        }

        return totalSeconds > 0 ? new ParseResult(totalSeconds) : null;
    }
}
