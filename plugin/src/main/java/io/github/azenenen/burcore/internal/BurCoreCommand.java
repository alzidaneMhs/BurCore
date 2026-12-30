package io.github.azenenen.burcore.internal;

import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

/** {@code /burcore status} */
final class BurCoreCommand implements TabExecutor {

    private static final String PERMISSION = "burcore.status";

    private final Diagnostics diagnostics;

    BurCoreCommand(Diagnostics diagnostics) {
        this.diagnostics = diagnostics;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] arguments) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Component.text("You are not allowed to do that.", NamedTextColor.RED));
            return true;
        }
        if (arguments.length != 1 || !arguments[0].equalsIgnoreCase("status")) {
            return false;
        }
        for (Diagnostics.Line line : diagnostics.report()) {
            sender.sendMessage(Component.text(line.text(), switch (line.kind()) {
                case TITLE -> NamedTextColor.GOLD;
                case GOOD -> NamedTextColor.GREEN;
                case NEUTRAL -> NamedTextColor.GRAY;
                case PROBLEM -> NamedTextColor.RED;
            }));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] arguments) {
        return arguments.length == 1 && sender.hasPermission(PERMISSION)
                && "status".startsWith(arguments[0].toLowerCase(Locale.ROOT)) ? List.of("status") : List.of();
    }
}
