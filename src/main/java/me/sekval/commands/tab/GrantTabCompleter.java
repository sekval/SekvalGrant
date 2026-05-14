package me.sekval.commands.tab;

import me.sekval.SekvalGrant;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class GrantTabCompleter implements TabCompleter {

    private final SekvalGrant plugin;

    public GrantTabCompleter(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender,
                                      Command command,
                                      String alias,
                                      String[] args) {

        List<String> suggestions = new ArrayList<>();

        // /grant <...>
        if (args.length == 1) {

            if (sender.hasPermission("sekvalgrant.menu")) {
                suggestions.add("menu");
            }

            if (sender.hasPermission("sekvalgrant.grant.me")) {
                suggestions.add("me");
            }

            if (sender.hasPermission("sekvalgrant.grant.toggle") || sender.hasPermission("sekvalgrant.toggle")) {
                suggestions.add("toggle");
            }

            if (sender.hasPermission("sekvalgrant.grant")) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (sender instanceof Player sp && sp.getUniqueId().equals(p.getUniqueId())) continue;
                    // ВАЖНО: тут теперь не трогаем storage на каждую клавишу TAB
                    if (!plugin.getTokenManager().isGiftsEnabledCached(p.getUniqueId())) continue;
                    suggestions.add(p.getName());
                }
            }

            return suggestions.stream()
                    .filter(s -> s.toLowerCase().startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        // /grant <player> <group>
        if (args.length == 2 && sender.hasPermission("sekvalgrant.grant")) {
            return plugin.getGroupPriority()
                    .stream()
                    .filter(g -> g.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        return List.of();
    }
}