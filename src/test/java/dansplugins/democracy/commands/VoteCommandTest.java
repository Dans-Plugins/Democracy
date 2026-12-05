package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.adapters.BukkitNameDirectory;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.objects.Voter;
import dansplugins.democracy.integrators.FactionLookup;
import dansplugins.democracy.services.StorageService;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VoteCommandTest {
    private FactionLookup factionLookup;
    private VoteCommand voteCommand;
    private PersistentData persistentData;
    private Player voter;
    private Player candidatePlayer;
    private UUID candidateUUID;
    private UUID otherCandidateUUID;
    private UUID offlineCandidateUUID;
    private Election election;
    private MockedStatic<Bukkit> bukkit;
    private StorageService storageService;

    @BeforeEach
    void setUp() {
        UUID voterUUID = UUID.randomUUID();
        voter = mock(Player.class);
        when(voter.getUniqueId()).thenReturn(voterUUID);

        candidateUUID = UUID.randomUUID();
        candidatePlayer = mock(Player.class);
        when(candidatePlayer.getUniqueId()).thenReturn(candidateUUID);
        when(candidatePlayer.getName()).thenReturn("CandidateName");

        otherCandidateUUID = UUID.randomUUID();
        Player otherCandidatePlayer = mock(Player.class);
        when(otherCandidatePlayer.getUniqueId()).thenReturn(otherCandidateUUID);
        when(otherCandidatePlayer.getName()).thenReturn("OtherCandidateName");

        offlineCandidateUUID = UUID.randomUUID();
        Player offlineCandidatePlayer = mock(Player.class);
        when(offlineCandidatePlayer.getUniqueId()).thenReturn(offlineCandidateUUID);

        UUID nonCandidateUUID = UUID.randomUUID();
        Player nonCandidatePlayer = mock(Player.class);
        when(nonCandidatePlayer.getUniqueId()).thenReturn(nonCandidateUUID);
        when(nonCandidatePlayer.getName()).thenReturn("NonCandidateName");

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getPlayer("CandidateName")).thenReturn(candidatePlayer);
        bukkit.when(() -> Bukkit.getPlayer("OtherCandidateName")).thenReturn(otherCandidatePlayer);
        bukkit.when(() -> Bukkit.getPlayer("NonCandidateName")).thenReturn(nonCandidatePlayer);
        bukkit.when(() -> Bukkit.getPlayer("NoSuchPlayer")).thenReturn(null);
        bukkit.when(() -> Bukkit.getPlayer("OfflineCandidateName")).thenReturn(null);
        stubOfflinePlayerName(candidateUUID, "CandidateName");
        stubOfflinePlayerName(otherCandidateUUID, "OtherCandidateName");
        stubOfflinePlayerName(offlineCandidateUUID, "OfflineCandidateName");
        stubOfflinePlayerName(nonCandidateUUID, "NonCandidateName");

        factionLookup = mock(FactionLookup.class);
        when(factionLookup.getFactionName(voter)).thenReturn("TestFaction");

        Democracy democracy = mock(Democracy.class);
        when(democracy.getFactionLookup()).thenReturn(factionLookup);

        persistentData = new PersistentData();
        storageService = mock(StorageService.class);
        voteCommand = new VoteCommand(democracy, TestElections.over(persistentData, storageService, factionLookup, voter), new BukkitNameDirectory());

        election = new Election(voter, "TestFaction");
        persistentData.addElection(election);
        Records.candidate(persistentData, candidatePlayer, election);
        Records.candidate(persistentData, otherCandidatePlayer, election);
        Records.candidate(persistentData, offlineCandidatePlayer, election);
    }

    private void stubOfflinePlayerName(UUID playerUUID, String name) {
        OfflinePlayer offlinePlayer = mock(OfflinePlayer.class);
        when(offlinePlayer.getName()).thenReturn(name);
        bukkit.when(() -> Bukkit.getOfflinePlayer(playerUUID)).thenReturn(offlinePlayer);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void failsWithNoArguments() {
        assertFalse(voteCommand.execute(voter, new String[0]));
    }

    @Test
    void withoutArgumentsTheUsageIsShown() {
        assertFalse(voteCommand.execute(voter));
        verify(voter).sendMessage(ChatColor.RED + "Usage: /d vote <candidate>");
    }

    @Test
    void onlyTheFirstArgumentNamesTheCandidate() {
        assertTrue(voteCommand.execute(voter, new String[] { "CandidateName", "OtherCandidateName" }));

        assertEquals(1, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
        assertEquals(0, persistentData.getCandidate(election.getUUID(), otherCandidateUUID).getNumVoter());
    }

    @Test
    void aCandidateCanVoteForThemselves() {
        when(factionLookup.getFactionName(candidatePlayer)).thenReturn("TestFaction");

        assertTrue(voteCommand.execute(candidatePlayer, new String[] { "CandidateName" }));

        assertEquals(1, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
        assertTrue(election.isVoter(candidateUUID));
    }

    @Test
    void theConsoleCannotVote() {
        CommandSender console = mock(CommandSender.class);

        assertFalse(voteCommand.execute(console, new String[] { "CandidateName" }));
        verify(console).sendMessage("This command cannot be used in the console.");
        assertEquals(0, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
    }

    @Test
    void aPlayerInNoFactionCannotVote() {
        when(factionLookup.getFactionName(voter)).thenReturn(null);

        assertFalse(voteCommand.execute(voter, new String[] { "CandidateName" }));
        verify(voter).sendMessage(ChatColor.RED + "You must be in a faction to vote in an election.");
        assertEquals(0, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
    }

    @Test
    void failsWhenTheFactionHasNoElection() {
        persistentData.removeElection(election);

        assertFalse(voteCommand.execute(voter, new String[] { "CandidateName" }));
        verify(voter).sendMessage(ChatColor.RED + "There is no election currently in progress in your faction.");
        verify(storageService, never()).save();
    }

    @Test
    void failsWhenTargetIsNotACandidate() {
        assertFalse(voteCommand.execute(voter, new String[] { "NoSuchPlayer" }));
    }

    @Test
    void failsWhenTargetIsAnOnlinePlayerWhoIsNotACandidate() {
        assertFalse(voteCommand.execute(voter, new String[] { "NonCandidateName" }));
        assertFalse(election.isVoter(voter.getUniqueId()));
    }

    @Test
    void succeedsAndRecordsVoteForACandidateWhoIsOffline() {
        assertTrue(voteCommand.execute(voter, new String[] { "OfflineCandidateName" }));

        assertEquals(1, persistentData.getCandidate(election.getUUID(), offlineCandidateUUID).getNumVoter());
    }

    @Test
    void matchesTheCandidateNameCaseInsensitively() {
        assertTrue(voteCommand.execute(voter, new String[] { "candidatename" }));

        assertEquals(1, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
    }

    @Test
    void succeedsAndRecordsVoteForCandidate() {
        assertTrue(voteCommand.execute(voter, new String[] { "CandidateName" }));

        Candidate candidate = persistentData.getCandidate(election.getUUID(), candidateUUID);
        assertEquals(1, candidate.getNumVoter());
    }

    @Test
    void votingSavesTheVoteStraightAway() {
        voteCommand.execute(voter, new String[] { "CandidateName" });

        verify(storageService).save();
    }

    @Test
    void aRejectedVoteDoesNotSave() {
        voteCommand.execute(voter, new String[] { "NoSuchPlayer" });

        verify(storageService, never()).save();
    }

    @Test
    void failsOnSecondVoteInSameElection() {
        voteCommand.execute(voter, new String[] { "CandidateName" });

        assertFalse(voteCommand.execute(voter, new String[] { "CandidateName" }));
    }

    @Test
    void aVoteForACandidateListedWithoutARecordCreatesTheRecord() {
        // Changed in the ports-and-adapters refactor: the election's list is the source of truth
        // (load repairs a missing record since #97), so this vote used to be refused and now counts.
        Election electionWithoutRecords = new Election(voter, "TestFaction");
        electionWithoutRecords.addCandidate(candidateUUID);
        persistentData.removeElection(election);
        persistentData.addElection(electionWithoutRecords);

        assertTrue(voteCommand.execute(voter, new String[] { "CandidateName" }));
        assertTrue(electionWithoutRecords.isVoter(voter.getUniqueId()));
        assertEquals(1, persistentData.getCandidate(electionWithoutRecords.getUUID(), candidateUUID).getNumVoter());
    }

    @Test
    void aLeftoverVoterRecordTheElectionDoesNotListIsReusedForTheVote() {
        // Changed in the ports-and-adapters refactor: whether someone has voted is read from the
        // election's list, so a leftover voter record no longer blocks the vote; it is reused.
        persistentData.addVoter(new Voter(voter, election));

        assertTrue(voteCommand.execute(voter, new String[] { "CandidateName" }));
        assertEquals(1, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
        assertEquals(1, persistentData.getVoters().size());
    }

    @Test
    void aPlayerWhoVotedInAnEarlierElectionStillGetsOneVoteInTheCurrentOne() {
        Election earlierElection = new Election(voter, "EarlierFaction");
        persistentData.addElection(earlierElection);
        Records.voter(persistentData, voter, earlierElection);

        assertTrue(voteCommand.execute(voter, new String[] { "CandidateName" }));
        assertFalse(voteCommand.execute(voter, new String[] { "OtherCandidateName" }));
        assertEquals(1, persistentData.getCandidate(election.getUUID(), candidateUUID).getNumVoter());
        assertEquals(0, persistentData.getCandidate(election.getUUID(), otherCandidateUUID).getNumVoter());
    }
}
