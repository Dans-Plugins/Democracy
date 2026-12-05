package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.voting.core.Elections;
import dansplugins.democracy.voting.model.VoterId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import preponderous.ponder.minecraft.bukkit.abs.AbstractPluginCommand;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * This command is intended to allow faction leaders to create elections.
 * @author Daniel McCoy Stephenson
 */
public class StartCommand extends AbstractPluginCommand {
    private final Democracy democracy;
    private final Elections elections;

    public StartCommand(Democracy democracy, Elections elections) {
        super(new ArrayList<>(Arrays.asList("start")), new ArrayList<>(Arrays.asList("d.start")));
        this.democracy = democracy;
        this.elections = elections;
    }

    @Override
    public boolean execute(CommandSender commandSender) {
        if (!(commandSender instanceof Player)) {
            commandSender.sendMessage("This command cannot be used in the console.");
            return false;
        }
        Player player = (Player) commandSender;

        String factionName = democracy.getFactionLookup().getFactionName(player);
        if (factionName == null) {
            player.sendMessage(ChatColor.RED + "You must be the owner of a faction to start an election.");
            return false;
        }

        switch (elections.start(VoterId.of(player.getUniqueId().toString()), factionName)) {
            case NOT_AUTHORISED:
                player.sendMessage(ChatColor.RED + "You must be the owner of a faction to start an election.");
                return false;
            case ALREADY_RUNNING:
                player.sendMessage(ChatColor.RED + "An election is already in progress.");
                return false;
            default:
                player.sendMessage(ChatColor.GREEN + "Election has been started.");
                return true;
        }
    }

    @Override
    public boolean execute(CommandSender commandSender, String[] args) {
        return execute(commandSender);
    }
}
