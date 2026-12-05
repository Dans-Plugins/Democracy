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
 * This command is intended to allow faction members to run as a candidate in the current election.
 * @author Daniel McCoy Stephenson
 */
public class RunCommand extends AbstractPluginCommand {
    private final Democracy democracy;
    private final Elections elections;

    public RunCommand(Democracy democracy, Elections elections) {
        super(new ArrayList<>(Arrays.asList("run")), new ArrayList<>(Arrays.asList("d.run")));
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
            player.sendMessage(ChatColor.RED + "You must be in a faction to run in an election.");
            return false;
        }

        switch (elections.nominate(VoterId.of(player.getUniqueId().toString()), factionName)) {
            case NO_ELECTION:
                player.sendMessage(ChatColor.RED + "There is no election currently in progress in your faction.");
                return false;
            case ALREADY_CANDIDATE:
                player.sendMessage(ChatColor.RED + "You are already a candidate in this election.");
                return false;
            case NOT_ELIGIBLE:
                player.sendMessage(ChatColor.RED + "You may not run in this election.");
                return false;
            default:
                player.sendMessage(ChatColor.GREEN + "You are now a candidate in the election.");
                return true;
        }
    }

    @Override
    public boolean execute(CommandSender commandSender, String[] strings) {
        return execute(commandSender);
    }
}
