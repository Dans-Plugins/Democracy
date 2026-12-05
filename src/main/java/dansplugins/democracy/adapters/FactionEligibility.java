package dansplugins.democracy.adapters;

import dansplugins.democracy.integrators.FactionLookup;
import dansplugins.democracy.voting.model.VoterId;
import dansplugins.democracy.voting.ports.Eligibility;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * {@link Eligibility} for faction elections, delegating to {@link FactionLookup} (which stays the
 * only code that talks to Medieval Factions). The commands resolve the scope from the player's own
 * faction, so any member may vote and stand; administering takes leading the faction.
 */
public final class FactionEligibility implements Eligibility {
    private final Supplier<FactionLookup> lookup;
    private final Function<UUID, Player> players;

    /**
     * @param lookup the faction lookup, read on each call (the plugin sets it in onEnable)
     * @param players the online player with a UUID, or null
     */
    public FactionEligibility(Supplier<FactionLookup> lookup, Function<UUID, Player> players) {
        this.lookup = lookup;
        this.players = players;
    }

    @Override
    public boolean mayVote(VoterId voter, String scope) {
        return true;
    }

    @Override
    public boolean mayStand(VoterId candidate, String scope) {
        return true;
    }

    @Override
    public boolean mayAdminister(VoterId person, String scope) {
        Player player = players.apply(UUID.fromString(person.value()));
        return player != null && lookup.get().leadsFaction(player);
    }
}
