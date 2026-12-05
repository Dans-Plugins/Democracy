package dansplugins.democracy.data;

import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.objects.Voter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Brings loaded election, candidate and voter records back into agreement after a crash
 * between the writes of a save (#97).
 *
 * <p>A candidacy is held both in {@link Election#getCandidateUUIDs()} and as a {@link Candidate}
 * record, a vote both in {@link Election}'s voter list and as a {@link Voter} record, and the vote
 * itself in {@link Candidate}'s voter list. A save writes the election file first, so after a crash
 * the election can be ahead of or behind the other two files.
 *
 * <p>Repairs only <em>add</em>: a missing link or record is created from the one that exists.
 * No stored vote, candidacy or record is ever removed. The one repair that removes something is
 * an entry in an election's voter list for a player whose vote and voter record are both missing:
 * a crash during {@code /d vote} after the election file was written, before the vote was stored
 * or confirmed to the player. They are unlisted so they can vote again. Records of an election
 * that no longer exists (a crash during {@code /d cancel}) are left as they are and reported.
 */
public final class RecordReconciler {

    private RecordReconciler() {
    }

    /**
     * Repairs the given lists in place.
     * @return One line per repair or unrepaired disagreement, for the log. Empty when the records agree.
     */
    public static List<String> reconcile(List<Election> elections, List<Candidate> candidates, List<Voter> voters) {
        List<String> report = new ArrayList<>();
        for (Election election : elections) {
            UUID electionUUID = election.getUUID();
            String where = " in the election of faction '" + election.getFactionName() + "' (" + electionUUID + ")";

            // A candidate record the election does not list: a crash during /d dropout. The player is
            // listed again, so the candidacy and its votes are kept; they can drop out again.
            for (Candidate candidate : candidates) {
                if (candidate.getElectionUUID().equals(electionUUID) && election.addCandidate(candidate.getPlayerUUID())) {
                    report.add("Restored candidate " + candidate.getPlayerUUID() + where
                            + ", whose candidate record had no entry in the election.");
                }
            }

            // A candidate the election lists without a record: a crash during /d run.
            for (UUID candidateUUID : election.getCandidateUUIDs()) {
                if (findCandidate(candidates, electionUUID, candidateUUID) == null) {
                    candidates.add(new Candidate(record(candidateUUID, electionUUID, "[]")));
                    report.add("Created the missing candidate record for " + candidateUUID + where + ".");
                }
            }

            // A stored vote whose voter the election does not list. Listing them keeps them from voting
            // twice. Votes are checked before voter records, so a voter record alone never lists anyone
            // whose vote is missing.
            for (Candidate candidate : candidates) {
                if (!candidate.getElectionUUID().equals(electionUUID)) {
                    continue;
                }
                for (UUID voterUUID : candidate.getVoterUUIDs()) {
                    if (election.addVoter(voterUUID)) {
                        report.add("Listed voter " + voterUUID + where + ", whose vote was stored but not listed.");
                    }
                }
            }
            for (Voter voter : voters) {
                if (voter.getElectionUUID().equals(electionUUID) && election.addVoter(voter.getPlayerUUID())) {
                    report.add("Listed voter " + voter.getPlayerUUID() + where + ", whose voter record was not listed.");
                }
            }

            for (UUID voterUUID : new ArrayList<>(election.getVoterUUIDs())) {
                boolean voteStored = hasStoredVote(candidates, electionUUID, voterUUID);
                boolean recordStored = findVoter(voters, electionUUID, voterUUID) != null;
                if (!voteStored && !recordStored) {
                    // A crash during /d vote after elections.json only: the vote was never stored and
                    // the player was never told it succeeded, so they may vote again.
                    election.removeVoter(voterUUID);
                    report.add("Unlisted voter " + voterUUID + where + ", whose vote was lost in a crash before it"
                            + " was confirmed to them. They can vote again.");
                } else if (!recordStored) {
                    voters.add(new Voter(record(voterUUID, electionUUID, null)));
                    report.add("Created the missing voter record for " + voterUUID + where + ".");
                }
                // A voter record with no stored vote is what /d dropout leaves for the dropped
                // candidate's voters (#62). That is not a disagreement and is left alone.
            }
        }

        for (Candidate candidate : candidates) {
            if (findElection(elections, candidate.getElectionUUID()) == null) {
                report.add("Candidate record for " + candidate.getPlayerUUID() + " belongs to election "
                        + candidate.getElectionUUID() + ", which no longer exists. Left as it is.");
            }
        }
        for (Voter voter : voters) {
            if (findElection(elections, voter.getElectionUUID()) == null) {
                report.add("Voter record for " + voter.getPlayerUUID() + " belongs to election "
                        + voter.getElectionUUID() + ", which no longer exists. Left as it is.");
            }
        }
        return report;
    }

    private static Map<String, String> record(UUID playerUUID, UUID electionUUID, String voterUUIDsJson) {
        Map<String, String> record = new HashMap<>();
        record.put("playerUUID", playerUUID.toString());
        record.put("electionUUID", electionUUID.toString());
        if (voterUUIDsJson != null) {
            record.put("voterUUIDs", voterUUIDsJson);
        }
        return record;
    }

    private static Election findElection(List<Election> elections, UUID electionUUID) {
        for (Election election : elections) {
            if (election.getUUID().equals(electionUUID)) {
                return election;
            }
        }
        return null;
    }

    private static Candidate findCandidate(List<Candidate> candidates, UUID electionUUID, UUID playerUUID) {
        for (Candidate candidate : candidates) {
            if (candidate.getElectionUUID().equals(electionUUID) && candidate.getPlayerUUID().equals(playerUUID)) {
                return candidate;
            }
        }
        return null;
    }

    private static Voter findVoter(List<Voter> voters, UUID electionUUID, UUID playerUUID) {
        for (Voter voter : voters) {
            if (voter.getElectionUUID().equals(electionUUID) && voter.getPlayerUUID().equals(playerUUID)) {
                return voter;
            }
        }
        return null;
    }

    private static boolean hasStoredVote(List<Candidate> candidates, UUID electionUUID, UUID voterUUID) {
        for (Candidate candidate : candidates) {
            if (candidate.getElectionUUID().equals(electionUUID) && candidate.isVoter(voterUUID)) {
                return true;
            }
        }
        return false;
    }
}
