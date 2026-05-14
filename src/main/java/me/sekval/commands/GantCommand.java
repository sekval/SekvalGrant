package me.sekval.commands;

import me.sekval.SekvalGrant;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class GantCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public GantCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (!(player.hasPermission("sekvalgrant.toggle") || player.hasPermission("sekvalgrant.grant.toggle"))) {
            player.sendMessage(plugin.getLang().get("no-permission"));
            return true;
        }

        if (args.length != 1 || !args[0].equalsIgnoreCase("toggle")) {
            player.sendMessage(plugin.getLang().get("usage-gant"));
            return true;
        }

        boolean enabled = plugin.getTokenManager().toggleGifts(player.getUniqueId());
        player.sendMessage(enabled
                ? plugin.getLang().get("toggle-now-on")
                : plugin.getLang().get("toggle-now-off"));
        return true;
    }
}
