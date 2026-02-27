package me.sekval.utils;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

/**
 * Команда-алиас, зарегистрированная динамически через CommandMap.
 * Просто перенаправляет выполнение на базовую команду (например: grant/token/sg).
 *
 * Важно: алиасы в Bukkit/Spigot/Paper "из конфига" не работают напрямую,
 * потому что сервер загружает алиасы только при регистрации команд.
 * Поэтому мы регистрируем отдельную команду, которая делает dispatchCommand.
 */
public class DynamicAliasCommand extends Command {

    private final String baseCommand;

    public DynamicAliasCommand(String alias, String baseCommand) {
        super(alias);
        this.baseCommand = baseCommand;
    }

    @Override
    public boolean execute(CommandSender sender, String label, String[] args) {
        String joined = String.join(" ", args);
        String cmdLine = baseCommand + (joined.isEmpty() ? "" : " " + joined);
        return Bukkit.dispatchCommand(sender, cmdLine);
    }
}
