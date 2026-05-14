package me.sekval.commands;

import me.sekval.SekvalGrant;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * /sg help
 * /sg reload
 *
 * Показывает только те команды, на которые у sender есть права.
 */
public class SgCommand implements CommandExecutor {

    private final SekvalGrant plugin;

    public SgCommand(SekvalGrant plugin) {
        this.plugin = plugin;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(plugin.getLang().get("help-header"));

        if (sender.hasPermission("sekvalgrant.grant")) {
            sender.sendMessage(plugin.getLang().get("help-grant"));
        }
        if (sender.hasPermission("sekvalgrant.menu")) {
            sender.sendMessage(plugin.getLang().get("help-grant-menu"));
        }
        if (sender.hasPermission("sekvalgrant.grant.me")) {
            sender.sendMessage(plugin.getLang().get("help-grant-me"));
        }
        if (sender.hasPermission("sekvalgrant.grant.toggle") || sender.hasPermission("sekvalgrant.toggle")){
            sender.sendMessage(plugin.getLang().get("help-toggle"));
        }
        // Token-команды считаем админскими
        if (sender.hasPermission("sekvalgrant.token.give")) {
            sender.sendMessage(plugin.getLang().get("help-token-give"));
        }
        if (sender.hasPermission("sekvalgrant.token.auto")) {
            sender.sendMessage(plugin.getLang().get("help-token-auto"));
        }
        if (sender.hasPermission("sekvalgrant.token.temp")) {
            sender.sendMessage(plugin.getLang().get("help-token-temp"));
        }

        if (sender.hasPermission("sekvalgrant.token.set")){
            sender.sendMessage(plugin.getLang().get("help-token-set"));
        }

        if (sender.hasPermission("sekvalgrant.token.add")){
            sender.sendMessage(plugin.getLang().get("help-token-add"));
        }

        if (sender.hasPermission("sekvalgrant.token.take")){
                sender.sendMessage(plugin.getLang().get("help-token-take"));
        }

        if (sender.hasPermission("sekvalgrant.reload")) {
            sender.sendMessage(plugin.getLang().get("help-reload"));
        }

        sender.sendMessage(plugin.getLang().get("help-footer"));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {

            if (!sender.hasPermission("sekvalgrant.reload")) {
                sender.sendMessage(plugin.getLang().get("no-permission"));
                return true;
            }

            plugin.reloadAll();

            sender.sendMessage(plugin.getLang().get("reload"));
            return true;
        }

        // неизвестный подкоманд
        sendHelp(sender);
        return true;
    }
}
