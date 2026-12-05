package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.ports.NameDirectory;
import dansplugins.democracy.voting.core.Elections;
import dansplugins.democracy.voting.model.ChoiceId;
import dansplugins.democracy.voting.model.Election;
import dansplugins.democracy.voting.model.VoterId;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import preponderous.ponder.minecraft.bukkit.abs.AbstractPluginCommand;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/**
 * This command is intended to allow faction members to vote for a candidate in the current election.
 * @author Daniel McCoy Stephenson
 */
public class VoteCommand extends AbstractPluginCommand {
    private final Democracy democracy;
    private final Elections elections;
    private final NameDirectory names;

    public VoteCommand(Democracy democracy, Elections elections, NameDirectory names) {
        super(new ArrayList<>(Arrays.asList("vote")), new ArrayList<>(Arrays.asList("d.vote")));
        this.democracy = democracy;
        this.elections = elections;
        this.names = names;
    }

    @Override
    public boolean execute(CommandSender commandSender) {
        commandSender.sendMessage(ChatColor.RED + "Usage: /d vote <candidate>");
        return false;
    }

    @Override
    public boolean execute(CommandSender commandSender, String[] args) {
        if (!(commandSender instanceof Player)) {
            commandSender.sendMessage("This command cannot be used in the console.");
            return false;
        }
        Player player = (Player) commandSender;

        if (args.length == 0) {
            return execute(commandSender);
        }

        String factionName = democracy.getFactionLookup().getFactionName(player);
        if (factionName == null) {
            player.sendMessage(ChatColor.RED + "You must be in a faction to vote in an election.");
            return false;
        }

        // The election is read first so the candidate's name can be matched against its ballot,
        // and so "already voted" is reported before an unknown name, as it always has been.
        VoterId voter = VoterId.of(player.getUniqueId().toString());
        Optional<Election> election = elections.electionIn(factionName);
        if (!election.isPresent()) {
            player.sendMessage(ChatColor.RED + "There is no election currently in progress in your faction.");
            return false;
        }
        if (election.get().hasVoted(voter)) {
            player.sendMessage(ChatColor.RED + "You have already voted in this election.");
            return false;
        }

        ChoiceId choice = findCandidateByName(election.get(), args[0]);
        if (choice == null) {
            player.sendMessage(ChatColor.RED + "That player is not a candidate in this election.");
            return false;
        }

        switch (elections.cast(voter, factionName, choice)) {
            case CAST:
                player.sendMessage(ChatColor.GREEN + "Your vote for " + names.nameOf(UUID.fromString(choice.value())) + " has been cast.");
                return true;
            case NO_ELECTION:
                player.sendMessage(ChatColor.RED + "There is no election currently in progress in your faction.");
                return false;
            case ALREADY_VOTED:
                player.sendMessage(ChatColor.RED + "You have already voted in this election.");
                return false;
            case UNKNOWN_CHOICE:
                player.sendMessage(ChatColor.RED + "That player is not a candidate in this election.");
                return false;
            default:
                player.sendMessage(ChatColor.RED + "You may not vote in this election.");
                return false;
        }
    }

    /**
     * Matches the name against the election's own candidates, so a candidate who is offline can still be voted for.
     */
    private ChoiceId findCandidateByName(Election election, String name) {
        for (ChoiceId choice : election.choices()) {
            String candidateName = names.nameOf(UUID.fromString(choice.value()));
            if (name.equalsIgnoreCase(candidateName)) {
                return choice;
            }
        }
        return null;
    }
}
