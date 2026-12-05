package dansplugins.democracy.commands;

import dansplugins.democracy.adapters.FactionEligibility;
import dansplugins.democracy.adapters.LegacyJsonElectionStore;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.integrators.FactionLookup;
import dansplugins.democracy.services.StorageService;
import dansplugins.democracy.voting.VotingService;
import dansplugins.democracy.voting.core.Elections;
import org.bukkit.entity.Player;

/** Wires {@link Elections} as the plugin does, over a test's records, lookup and players. */
final class TestElections {
    private TestElections() {
    }

    static Elections over(PersistentData persistentData, StorageService storageService, FactionLookup lookup,
                          Player... players) {
        return VotingService.create(new LegacyJsonElectionStore(persistentData, storageService),
                new FactionEligibility(() -> lookup, uuid -> {
                    for (Player player : players) {
                        if (uuid.equals(player.getUniqueId())) {
                            return player;
                        }
                    }
                    return null;
                }));
    }
}
