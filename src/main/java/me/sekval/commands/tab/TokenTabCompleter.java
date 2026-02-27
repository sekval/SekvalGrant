package me.sekval.commands.tab;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import me.sekval.SekvalGrant;

public class TokenTabCompleter implements TabCompleter {

    private final SekvalGrant plugin;

    public TokenTabCompleter(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd,
                                      String alias, String[] args) {

        if (args.length == 1) {
            return List.of("give", "auto", "temp");
        }

        if (args.length == 2 &&
                (args[0].equalsIgnoreCase("give")
                        || args[0].equalsIgnoreCase("auto")
                        || args[0].equalsIgnoreCase("temp"))) {

            return Bukkit.getOnlinePlayers()
                    .stream()
                    .map(Player::getName)
                    .collect(Collectors.toList());
        }

        if (args.length == 3 &&
                (args[0].equalsIgnoreCase("give")
                        || args[0].equalsIgnoreCase("auto")
                        || args[0].equalsIgnoreCase("temp"))) {

            return new ArrayList<>(plugin.getGroupPriority());
        }

        return List.of();
    }
}