package me.sekval;

import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.TimeUnit;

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
                int amount = plugin.getTokenManager().getTokens(player.getUniqueId(), g);
                sender.sendMessage("§7" + g + ": §f" + amount);
            }
            return true;
        }

        // ================= token give <player> <group> =================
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

        // ================= token auto <player> <group> =================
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

            User targetUser = plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).join();

            int newIndex = priority.indexOf(groupName);
            int currentIndex = -1;

            for (String g : priority) {
                if (targetUser.getInheritedGroups(targetUser.getQueryOptions())
                        .stream().anyMatch(gr -> gr.getName().equalsIgnoreCase(g))) {
                    currentIndex = priority.indexOf(g);
                }
            }

            // выше -> дать группу напрямую
            if (newIndex > currentIndex) {
                priority.forEach(g -> targetUser.data().remove(InheritanceNode.builder(g).build()));
                targetUser.data().add(InheritanceNode.builder(groupName).build());
                plugin.getLuckPerms().getUserManager().saveUser(targetUser);

                sender.sendMessage(plugin.getLang().get("group-auto-upgraded"));
                return true;
            }

            // равна -> токен
            if (newIndex == currentIndex) {
                plugin.getTokenManager().addToken(target.getUniqueId(), groupName, 1);
                sender.sendMessage(plugin.getLang().get("group-auto-token-equal"));
                return true;
            }

            // ниже -> токен
            if (newIndex < currentIndex) {
                plugin.getTokenManager().addToken(target.getUniqueId(), groupName, 1);
                sender.sendMessage(plugin.getLang().get("group-auto-token-lower"));
                return true;
            }

            return true;
        }

        // ================= token temp <player> <group> [duration] =================
        // Примеры:
        // /token temp Alex vip 30d
        // /token temp Alex vip 30d 2h 3m 1s
        // /token temp Alex vip 1h30m
        // /token temp Alex vip 90m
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
            String prettyTime;

            // если время не указали — берем default days из конфига
            if (args.length == 3) {
                int days = plugin.getConfig().getInt("temp-group-settings.default-duration-days", 30);
                if (days <= 0) {
                    sender.sendMessage(plugin.getLang().get("config-invalid-days"));
                    return true;
                }
                seconds = days * 86400L;
                prettyTime = formatSeconds(seconds);
            } else {
                ParseResult pr = parseDuration(args, 3);
                if (pr == null || pr.seconds <= 0) {
                    sender.sendMessage(plugin.getLang().get("duration-invalid"));
                    sender.sendMessage(plugin.getLang().get("temp-usage"));
                    return true;
                }
                seconds = pr.seconds;
                prettyTime = pr.pretty;
            }

            User user = plugin.getLuckPerms().getUserManager().loadUser(target.getUniqueId()).join();

            InheritanceNode node = InheritanceNode.builder(groupName)
                    .expiry(seconds, TimeUnit.SECONDS)
                    .build();

            user.data().add(node);
            plugin.getLuckPerms().getUserManager().saveUser(user);

            sender.sendMessage(plugin.getLang().get("token-temp-success-time")
                    .replace("{player}", target.getName())
                    .replace("{group}", groupName)
                    .replace("{time}", prettyTime));

            return true;
        }

        return false;
    }

    // ===== Helpers for /token temp duration parsing =====

    private static class ParseResult {
        final long seconds;
        final String pretty;

        ParseResult(long seconds, String pretty) {
            this.seconds = seconds;
            this.pretty = pretty;
        }
    }

    /**
     * Parses duration from args starting at startIndex.
     * Supports:
     *  - separated: "30d 2h 3m 1s"
     *  - combined: "1h30m", "30d2h", "90m", "3600s"
     */
    private ParseResult parseDuration(String[] args, int startIndex) {
        long total = 0;

        // Join duration parts into one string without spaces: "30d2h3m1s"
        StringBuilder sb = new StringBuilder();
        for (int i = startIndex; i < args.length; i++) {
            sb.append(args[i].toLowerCase().trim());
        }
        String s = sb.toString();

        int i = 0;
        boolean foundAny = false;

        while (i < s.length()) {
            int j = i;
            while (j < s.length() && Character.isDigit(s.charAt(j))) j++;
            if (j == i) return null;

            long value;
            try {
                value = Long.parseLong(s.substring(i, j));
            } catch (NumberFormatException ex) {
                return null;
            }
            if (value <= 0) return null;

            if (j >= s.length()) return null;
            char unit = s.charAt(j);

            switch (unit) {
                case 'd' -> total += value * 86400L;
                case 'h' -> total += value * 3600L;
                case 'm' -> total += value * 60L;
                case 's' -> total += value;
                default -> {
                    return null;
                }
            }

            foundAny = true;
            i = j + 1;
        }

        if (!foundAny || total <= 0) return null;
        return new ParseResult(total, formatSeconds(total));
    }

    /** Formats seconds like: "30d 2h 3m 1s" (skipping zero parts). */
    private String formatSeconds(long seconds) {
        long s = seconds;

        long d = s / 86400L;
        s %= 86400L;

        long h = s / 3600L;
        s %= 3600L;

        long m = s / 60L;
        s %= 60L;

        StringBuilder out = new StringBuilder();
        if (d > 0) out.append(d).append("d ");
        if (h > 0) out.append(h).append("h ");
        if (m > 0) out.append(m).append("m ");
        if (s > 0 || out.length() == 0) out.append(s).append("s");

        return out.toString().trim();
    }
}