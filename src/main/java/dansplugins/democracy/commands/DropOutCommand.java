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
 * This class is intended to allow candidates to drop out of the current election.
 * @author Daniel McCoy Stephenson
 */
public class DropOutCommand extends AbstractPluginCommand {
    private final Democracy democracy;
    private final Elections elections;

    public DropOutCommand(Democracy democracy, Elections elections) {
        super(new ArrayList<>(Arrays.asList("dropout")), new ArrayList<>(Arrays.asList("d.dropout")));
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
            player.sendMessage(ChatColor.RED + "You must be in a faction to drop out of an election.");
            return false;
        }

        switch (elections.withdraw(VoterId.of(player.getUniqueId().toString()), factionName)) {
            case NOT_A_CANDIDATE:
                player.sendMessage(ChatColor.RED + "You are not currently a candidate in an election.");
                return false;
            default:
                player.sendMessage(ChatColor.GREEN + "You have dropped out of the election.");
                return true;
        }
    }

    @Override
    public boolean execute(CommandSender commandSender, String[] strings) {
        return execute(commandSender);
    }
}
