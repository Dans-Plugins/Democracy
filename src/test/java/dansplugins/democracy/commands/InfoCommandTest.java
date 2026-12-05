package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.adapters.BukkitNameDirectory;
import dansplugins.democracy.services.StorageService;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.integrators.FactionLookup;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InfoCommandTest {
    private FactionLookup factionLookup;
    private InfoCommand infoCommand;
    private PersistentData persistentData;
    private Player player;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() {
        UUID playerUUID = UUID.randomUUID();
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(playerUUID);

        OfflinePlayer offlinePlayer = mock(OfflinePlayer.class);
        when(offlinePlayer.getName()).thenReturn("PlayerName");
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getOfflinePlayer(playerUUID)).thenReturn(offlinePlayer);

        factionLookup = mock(FactionLookup.class);
        when(factionLookup.getFactionName(player)).thenReturn("TestFaction");

        Democracy democracy = mock(Democracy.class);
        when(democracy.getFactionLookup()).thenReturn(factionLookup);

        persistentData = new PersistentData();
        infoCommand = new InfoCommand(democracy, TestElections.over(persistentData, mock(StorageService.class), factionLookup, player), new BukkitNameDirectory());
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void argumentsAreIgnored() {
        persistentData.addElection(new Election(player, "TestFaction"));

        assertTrue(infoCommand.execute(player, new String[] { "anything" }));
        verify(player).sendMessage(ChatColor.AQUA + "=== Election Info ===");
    }

    @Test
    void failsWhenNoElectionInProgress() {
        assertFalse(infoCommand.execute(player));
    }

    @Test
    void succeedsWhenElectionInProgress() {
        Election election = new Election(player, "TestFaction");
        persistentData.addElection(election);
        Records.candidate(persistentData, player, election);

        assertTrue(infoCommand.execute(player));
    }

    @Test
    void aPlayerInNoFactionIsToldSo() {
        when(factionLookup.getFactionName(player)).thenReturn(null);

        assertFalse(infoCommand.execute(player));
        verify(player).sendMessage(ChatColor.RED + "You must be in a faction to view election information.");
    }

    @Test
    void theConsoleCannotViewElectionInfo() {
        CommandSender console = mock(CommandSender.class);

        assertFalse(infoCommand.execute(console));
        verify(console).sendMessage("This command cannot be used in the console.");
    }

    @Test
    void listsTheCreatorThenEachCandidateWithTheirVoteCount() {
        Election election = new Election(player, "TestFaction");
        persistentData.addElection(election);
        Player candidatePlayer = playerNamed("CandidateName");
        Records.candidate(persistentData, candidatePlayer, election);
        Candidate candidate = persistentData.getCandidate(election.getUUID(), candidatePlayer.getUniqueId());
        candidate.addVoter(UUID.randomUUID());
        candidate.addVoter(UUID.randomUUID());

        assertTrue(infoCommand.execute(player));

        InOrder messages = inOrder(player);
        messages.verify(player).sendMessage(ChatColor.AQUA + "=== Election Info ===");
        messages.verify(player).sendMessage(ChatColor.AQUA + "Started by: PlayerName");
        messages.verify(player).sendMessage(ChatColor.AQUA + "CandidateName: 2 vote(s)");
    }

    @Test
    void aPlayerWhoseNameIsUnknownIsShownByUUID() {
        Election election = new Election(player, "TestFaction");
        persistentData.addElection(election);
        Player candidatePlayer = playerNamed(null);
        Records.candidate(persistentData, candidatePlayer, election);

        assertTrue(infoCommand.execute(player));

        verify(player).sendMessage(ChatColor.AQUA + candidatePlayer.getUniqueId().toString() + ": 0 vote(s)");
    }

    @Test
    void aCandidateWithNoCandidateRecordIsShownWithNoVotes() {
        Election election = new Election(player, "TestFaction");
        persistentData.addElection(election);
        Player candidatePlayer = playerNamed("CandidateName");
        election.addCandidate(candidatePlayer.getUniqueId());

        assertTrue(infoCommand.execute(player));

        verify(player).sendMessage(ChatColor.AQUA + "CandidateName: 0 vote(s)");
    }

    /** A player whose offline record reports the given name, or no name when it is null. */
    private Player playerNamed(String name) {
        UUID uuid = UUID.randomUUID();
        Player namedPlayer = mock(Player.class);
        when(namedPlayer.getUniqueId()).thenReturn(uuid);
        OfflinePlayer offlinePlayer = mock(OfflinePlayer.class);
        when(offlinePlayer.getName()).thenReturn(name);
        bukkit.when(() -> Bukkit.getOfflinePlayer(uuid)).thenReturn(offlinePlayer);
        return namedPlayer;
    }
}
