package me.sekval;

import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import javax.imageio.spi.ImageOutputStreamSpi;

public class SgCommand implements CommandExecutor {

    private final SekvalGrant plugin;
    private void sendHelp(CommandSender sender) {

        sender.sendMessage("§7========= §6SekvalGrant §7=========");

        if (sender.hasPermission("sekvalgrant.grant")) {
            sender.sendMessage("§e• /grant <player> <group> §7- выдать группу за токен");
        }

        if (sender.hasPermission("sekvalgrant.token.me")) {
            sender.sendMessage("§e• /token me §7- посмотреть баланс токенов");
        }

        if (sender.hasPermission("sekvalgrant.token.give")) {
            sender.sendMessage("§e• /token give <player> <group> §7- выдать токен");
        }

        if (sender.hasPermission("sekvalgrant.token.auto")) {
            sender.sendMessage("§e• /token auto <player> <group> §7- авто-выдача");
        }

        if (sender.hasPermission("sekvalgrant.reload")) {
            sender.sendMessage("§e• /sg reload §7- перезагрузить плагин");
        }

        sender.sendMessage("§7===========================");
    }

    public SgCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        if (!sender.hasPermission("sekvalgrant.admin")) {
            sender.sendMessage(plugin.getLang().get("no-permission"));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(plugin.getLang().get("help-admin"));
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {

            plugin.reloadConfig();
            plugin.getLang().load();
            plugin.getTokenManager().reload();

            sender.sendMessage(plugin.getLang().get("reload"));
            return true;
        }

        if (args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(plugin.getLang().get("help-admin"));
            return true;
        }

        return false;
    }
}