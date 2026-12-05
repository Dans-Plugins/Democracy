package dansplugins.democracy.data;

import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.objects.Voter;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Each test builds the state a crash between two of a save's writes leaves on disk (#97).
 * A save writes elections.json, then candidates.json, then voters.json.
 */
class RecordReconcilerTest {
    private Player owner;
    private Player alice;
    private Player bob;
    private Election election;
    private List<Election> elections;
    private List<Candidate> candidates;
    private List<Voter> voters;

    @BeforeEach
    void setUp() {
        owner = player();
        alice = player();
        bob = player();
        election = new Election(owner, "TestFaction");
        elections = new ArrayList<>();
        elections.add(election);
        candidates = new ArrayList<>();
        voters = new ArrayList<>();
    }

    @Test
    void consistentRecordsAreLeftAsTheyAre() {
        Candidate candidate = candidate(alice);
        vote(bob, candidate);

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(report.isEmpty(), report.toString());
        assertEquals(1, election.getCandidateUUIDs().size());
        assertEquals(1, election.getVoterUUIDs().size());
        assertEquals(1, candidates.size());
        assertEquals(1, voters.size());
    }

    @Test
    void crashDuringDropOutListsTheCandidateAgainWithTheirVotes() {
        Candidate candidate = candidate(alice);
        vote(bob, candidate);
        election.removeCandidate(alice.getUniqueId()); // elections.json written, candidates.json not

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(election.isCandidate(alice.getUniqueId()));
        assertEquals(1, candidates.size());
        assertEquals(1, candidate.getNumVoter());
        assertEquals(1, report.size(), report.toString());
    }

    @Test
    void crashDuringRunCreatesTheMissingCandidateRecordWithNoVotes() {
        election.addCandidate(alice.getUniqueId()); // elections.json written, candidates.json not

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertEquals(1, candidates.size());
        Candidate created = candidates.get(0);
        assertEquals(alice.getUniqueId(), created.getPlayerUUID());
        assertEquals(election.getUUID(), created.getElectionUUID());
        assertEquals(0, created.getNumVoter());
        assertEquals(1, report.size(), report.toString());
    }

    @Test
    void crashDuringVoteAfterTheCandidatesFileCreatesTheMissingVoterRecord() {
        Candidate candidate = candidate(alice);
        election.addVoter(bob.getUniqueId());
        candidate.addVoter(bob.getUniqueId()); // voters.json not written

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertEquals(1, voters.size());
        assertEquals(bob.getUniqueId(), voters.get(0).getPlayerUUID());
        assertEquals(election.getUUID(), voters.get(0).getElectionUUID());
        assertEquals(1, report.size(), report.toString());
    }

    @Test
    void crashDuringVoteBeforeTheCandidatesFileFreesTheVoterToVoteAgain() {
        candidate(alice);
        election.addVoter(bob.getUniqueId()); // only elections.json written: the vote itself is lost

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertFalse(election.isVoter(bob.getUniqueId()));
        assertTrue(voters.isEmpty());
        assertEquals(1, report.size(), report.toString());
        assertTrue(report.get(0).contains("can vote again"), report.toString());
    }

    @Test
    void votersOfACandidateWhoDroppedOutAreLeftAloneWithoutAWarning() {
        Candidate candidate = candidate(alice);
        vote(bob, candidate);
        // a completed /d dropout: the candidate and their votes are gone, the voter stays listed (#62)
        candidates.remove(candidate);
        election.removeCandidate(alice.getUniqueId());

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(report.isEmpty(), report.toString());
        assertTrue(election.isVoter(bob.getUniqueId()));
        assertEquals(1, voters.size());
    }

    @Test
    void aStoredVoteWhoseVoterIsNotListedIsListedSoTheyCannotVoteTwice() {
        Candidate candidate = candidate(alice);
        candidate.addVoter(bob.getUniqueId());
        voters.add(new Voter(bob, election));

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(election.isVoter(bob.getUniqueId()));
        assertEquals(1, report.size(), report.toString());
    }

    @Test
    void aVoterRecordWhoseVoterIsNotListedIsListed() {
        candidate(alice);
        voters.add(new Voter(bob, election));

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(election.isVoter(bob.getUniqueId()));
        assertTrue(report.stream().anyMatch(line -> line.contains("voter record was not listed")), report.toString());
    }

    @Test
    void recordsOfACancelledElectionAreKeptAndReported() {
        Candidate candidate = candidate(alice);
        vote(bob, candidate);
        elections.clear(); // crash during /d cancel: elections.json written, the others not

        List<String> report = RecordReconciler.reconcile(elections, candidates, voters);

        assertEquals(1, candidates.size());
        assertEquals(1, voters.size());
        assertEquals(2, report.size(), report.toString());
    }

    @Test
    void reconcilingTwiceRepairsNothingTheSecondTime() {
        election.addCandidate(alice.getUniqueId());
        Candidate orphan = new Candidate(bob, election);
        candidates.add(orphan);
        voters.add(new Voter(owner, election));
        orphan.addVoter(owner.getUniqueId());
        RecordReconciler.reconcile(elections, candidates, voters);

        List<String> second = RecordReconciler.reconcile(elections, candidates, voters);

        assertTrue(second.isEmpty(), second.toString());
    }

    private Candidate candidate(Player player) {
        Candidate candidate = new Candidate(player, election);
        candidates.add(candidate);
        election.addCandidate(player.getUniqueId());
        return candidate;
    }

    private void vote(Player voter, Candidate candidate) {
        election.addVoter(voter.getUniqueId());
        candidate.addVoter(voter.getUniqueId());
        voters.add(new Voter(voter, election));
    }

    private static Player player() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }
}
