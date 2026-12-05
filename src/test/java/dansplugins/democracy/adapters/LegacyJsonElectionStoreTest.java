package dansplugins.democracy.adapters;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.services.StorageService;
import dansplugins.democracy.voting.ElectionStoreContract;
import dansplugins.democracy.voting.model.ChoiceId;
import dansplugins.democracy.voting.model.Election;
import dansplugins.democracy.voting.model.ElectionId;
import dansplugins.democracy.voting.model.VoterId;
import dansplugins.democracy.voting.ports.ElectionStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The store contract, plus what this store adds: faction names ignoring case, and real files. */
class LegacyJsonElectionStoreTest extends ElectionStoreContract {
    @TempDir
    Path tempDir;

    @Override
    protected ElectionStore newStore() {
        return storeOver(tempDir.resolve("Democracy-" + UUID.randomUUID()));
    }

    private static LegacyJsonElectionStore storeOver(Path folder) {
        Democracy democracy = mock(Democracy.class);
        when(democracy.getDataFolder()).thenReturn(folder.toFile());
        when(democracy.getLogger()).thenReturn(Logger.getLogger("LegacyJsonElectionStoreTest"));
        PersistentData persistentData = new PersistentData();
        StorageService storageService = new StorageService(democracy, persistentData);
        assertTrue(storageService.load());
        return new LegacyJsonElectionStore(persistentData, storageService);
    }

    @Test
    void factionNamesAreComparedIgnoringCase() {
        ElectionStore store = newStore();
        store.add(new Election(ElectionId.of(UUID.randomUUID().toString()), "Red",
                LocalDateTime.of(2026, 12, 4, 22, 0), VoterId.of(UUID.randomUUID().toString())));

        assertTrue(store.findIn("rED").isPresent());
    }

    @Test
    void everyChangeIsOnDiskForTheNextServerStart() {
        Path folder = tempDir.resolve("restart");
        ElectionStore store = storeOver(folder);
        Election election = new Election(ElectionId.of(UUID.randomUUID().toString()), "Red",
                LocalDateTime.of(2026, 12, 4, 22, 0), VoterId.of(UUID.randomUUID().toString()));
        store.add(election);
        ChoiceId choice = ChoiceId.of(UUID.randomUUID().toString());
        VoterId voter = VoterId.of(UUID.randomUUID().toString());
        election.addChoice(choice);
        election.recordVote(voter, choice);
        store.update(election);

        Election reloaded = storeOver(folder).findIn("Red").get();

        assertEquals(election.id(), reloaded.id());
        assertEquals(election.createdAt(), reloaded.createdAt());
        assertEquals(election.choices(), reloaded.choices());
        assertEquals(election.votesFor(choice), reloaded.votesFor(choice));
    }
}
