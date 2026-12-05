package dansplugins.democracy.commands;

import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.objects.Voter;
import org.bukkit.entity.Player;

/**
 * Puts saved records straight into {@link PersistentData}, the state the commands read through
 * {@code LegacyJsonElectionStore}, the way the removed factories did.
 */
final class Records {
    private Records() {
    }

    static Candidate candidate(PersistentData persistentData, Player player, Election election) {
        Candidate candidate = new Candidate(player, election);
        if (!persistentData.addCandidate(candidate)) {
            return null;
        }
        election.addCandidate(candidate.getPlayerUUID());
        return candidate;
    }

    static Voter voter(PersistentData persistentData, Player player, Election election) {
        Voter voter = new Voter(player, election);
        if (!persistentData.addVoter(voter)) {
            return null;
        }
        election.addVoter(voter.getPlayerUUID());
        return voter;
    }
}
