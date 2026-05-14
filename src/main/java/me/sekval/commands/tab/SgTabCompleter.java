package me.sekval.commands.tab;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SgTabCompleter implements TabCompleter {

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.add("help");
            if (sender.hasPermission("sekvalgrant.reload")) {
                suggestions.add("reload");
            }

            final String start = args[0].toLowerCase();
            return suggestions.stream()
                    .filter(s -> s.toLowerCase().startsWith(start))
                    .collect(Collectors.toList());
        }

        return List.of();
    }
}
