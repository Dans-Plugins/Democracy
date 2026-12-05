package dansplugins.democracy.commands;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.adapters.FactionEligibility;
import dansplugins.democracy.adapters.LegacyJsonElectionStore;
import dansplugins.democracy.voting.core.Elections;
import dansplugins.democracy.voting.model.ElectionId;
import java.time.Clock;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.integrators.FactionLookup;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.services.StorageService;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StartCommandTest {
    private Democracy democracy;
    private StartCommand startCommand;
    private PersistentData persistentData;
    private Player player;
    private FactionLookup factionLookup;
    private StorageService storageService;

    @BeforeEach
    void setUp() {
        UUID playerUUID = UUID.randomUUID();
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(playerUUID);

        factionLookup = mock(FactionLookup.class);
        when(factionLookup.getFactionName(player)).thenReturn("TestFaction");
        when(factionLookup.leadsFaction(player)).thenReturn(true);

        democracy = mock(Democracy.class);
        when(democracy.getFactionLookup()).thenReturn(factionLookup);

        persistentData = new PersistentData();
        storageService = mock(StorageService.class);
        startCommand = new StartCommand(democracy, TestElections.over(persistentData, storageService, factionLookup, player));
    }

    @Test
    void firstElectionInFactionSucceeds() {
        assertTrue(startCommand.execute(player));
        assertTrue(persistentData.getElectionForFaction("TestFaction") != null);
    }

    @Test
    void successMessageIsGreenRatherThanTheColourUsedForErrors() {
        startCommand.execute(player);

        verify(player).sendMessage(ChatColor.GREEN + "Election has been started.");
    }

    @Test
    void startingAnElectionSavesItStraightAway() {
        startCommand.execute(player);

        verify(storageService).save();
    }

    @Test
    void aRejectedStartDoesNotSave() {
        when(factionLookup.leadsFaction(player)).thenReturn(false);

        startCommand.execute(player);

        verify(storageService, never()).save();
    }

    @Test
    void secondElectionInSameFactionIsRejected() {
        startCommand.execute(player);

        assertFalse(startCommand.execute(player));
    }

    @Test
    void aRejectedSecondElectionSaysOneIsInProgressAndDoesNotSaveAgain() {
        startCommand.execute(player);

        startCommand.execute(player);

        verify(player).sendMessage(ChatColor.RED + "An election is already in progress.");
        verify(storageService, times(1)).save();
    }

    @Test
    void anElectionTheStoreRefusesIsReportedAndNotSaved() {
        // the store refuses an election whose id it already holds, as the factory refused one
        Election other = new Election(player, "OtherFaction");
        persistentData.addElection(other);
        Elections refusing = new Elections(new LegacyJsonElectionStore(persistentData, storageService),
                new FactionEligibility(() -> factionLookup, uuid -> player),
                () -> ElectionId.of(other.getUUID().toString()), Clock.systemDefaultZone());
        StartCommand command = new StartCommand(democracy, refusing);

        assertFalse(command.execute(player));
        verify(player).sendMessage(ChatColor.RED + "An election is already in progress.");
        verify(storageService, never()).save();
    }

    @Test
    void theElectionBelongsToTheFactionAndRecordsWhoStartedIt() {
        startCommand.execute(player);

        Election election = persistentData.getElectionForFaction("TestFaction");
        assertEquals("TestFaction", election.getFactionName());
        assertEquals(player.getUniqueId(), election.getCreator());
    }

    @Test
    void argumentsAreIgnored() {
        assertTrue(startCommand.execute(player, new String[] { "anything" }));
        assertTrue(persistentData.getElectionForFaction("TestFaction") != null);
    }

    @Test
    void aMemberWhoDoesNotLeadTheFactionCannotStartAnElection() {
        when(factionLookup.leadsFaction(player)).thenReturn(false);

        assertFalse(startCommand.execute(player));
        assertTrue(persistentData.getElectionForFaction("TestFaction") == null);
    }

    @Test
    void aPlayerInNoFactionCannotStartAnElection() {
        when(factionLookup.getFactionName(player)).thenReturn(null);

        assertFalse(startCommand.execute(player));
        verify(player).sendMessage(ChatColor.RED + "You must be the owner of a faction to start an election.");
        verify(storageService, never()).save();
    }

    @Test
    void theConsoleCannotStartAnElection() {
        CommandSender console = mock(CommandSender.class);

        assertFalse(startCommand.execute(console));
        verify(console).sendMessage("This command cannot be used in the console.");
        verify(storageService, never()).save();
    }
}
