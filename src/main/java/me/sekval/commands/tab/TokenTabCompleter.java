package me.sekval.commands.tab;

import me.sekval.SekvalGrant;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class TokenTabCompleter implements TabCompleter {

    private final SekvalGrant plugin;

    public TokenTabCompleter(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        if (args.length == 1) {
            List<String> subs = new ArrayList<>();
            subs.add("give");
            subs.add("auto");
            subs.add("temp");
            subs.add("set");
            subs.add("add");
            subs.add("take");

            String start = args[0].toLowerCase();
            return subs.stream()
                    .filter(s -> s.startsWith(start))
                    .collect(Collectors.toList());
        }

        String sub = args[0].toLowerCase();

        if (args.length == 2) {
            // player
            if (List.of("give", "auto", "temp", "set", "add", "take").contains(sub)) {
                String start = args[1].toLowerCase();
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(n -> n.toLowerCase().startsWith(start))
                        .collect(Collectors.toList());
            }
        }

        if (args.length == 3) {
            // group
            if (List.of("give", "auto", "temp", "set", "add", "take").contains(sub)) {
                String start = args[2].toLowerCase();
                return plugin.getGroupPriority().stream()
                        .filter(g -> g.toLowerCase().startsWith(start))
                        .collect(Collectors.toList());
            }
        }

        if (args.length == 4) {
            // amount / duration hint
            if (List.of("set", "add", "take").contains(sub)) {
                return List.of("1", "5", "10", "25", "50", "100");
            }
            if (sub.equals("temp")) {
                return List.of("30d", "7d", "24h", "12h", "1h", "30m");
            }
        }

        return List.of();
    }
}
