package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.ports.NameDirectory;
import dansplugins.democracy.voting.core.Elections;
import dansplugins.democracy.voting.model.ChoiceId;
import dansplugins.democracy.voting.model.Election;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import preponderous.ponder.minecraft.bukkit.abs.AbstractPluginCommand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * This command is intended to allow faction members to view information about the current election.
 * @author Daniel McCoy Stephenson
 */
public class InfoCommand extends AbstractPluginCommand {
    private final Democracy democracy;
    private final Elections elections;
    private final NameDirectory names;

    public InfoCommand(Democracy democracy, Elections elections, NameDirectory names) {
        super(new ArrayList<>(Arrays.asList("info")), new ArrayList<>(Arrays.asList("d.info")));
        this.democracy = democracy;
        this.elections = elections;
        this.names = names;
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
            player.sendMessage(ChatColor.RED + "You must be in a faction to view election information.");
            return false;
        }

        Optional<Election> found = elections.electionIn(factionName);
        if (!found.isPresent()) {
            player.sendMessage(ChatColor.RED + "There is no election currently in progress in your faction.");
            return false;
        }
        Election election = found.get();

        player.sendMessage(ChatColor.AQUA + "=== Election Info ===");
        player.sendMessage(ChatColor.AQUA + "Started by: " + getPlayerName(election.createdBy().value()));
        for (ChoiceId choice : election.choices()) {
            player.sendMessage(ChatColor.AQUA + getPlayerName(choice.value()) + ": " + election.votesFor(choice).size() + " vote(s)");
        }
        return true;
    }

    @Override
    public boolean execute(CommandSender commandSender, String[] args) {
        return execute(commandSender);
    }

    private String getPlayerName(String playerUUID) {
        String name = names.nameOf(UUID.fromString(playerUUID));
        return name == null ? playerUUID : name;
    }
}
