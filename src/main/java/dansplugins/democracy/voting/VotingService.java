package dansplugins.democracy.voting;

import dansplugins.democracy.voting.adapters.RandomUuidIds;
import dansplugins.democracy.voting.core.Elections;
import dansplugins.democracy.voting.ports.ElectionStore;
import dansplugins.democracy.voting.ports.Eligibility;

import java.time.Clock;

/**
 * Composition root of the voting package: builds {@link Elections} with the production defaults
 * for the ports a caller rarely chooses (random UUID ids, the system clock). The store and the
 * eligibility rules are always the caller's choice.
 *
 * <pre>
 * callers (commands) → VotingService → core.Elections → ports ← adapters
 * </pre>
 *
 * <table>
 *   <caption>Ports and adapters</caption>
 *   <tr><th>Port</th><th>Adapters in this package</th><th>Adapters in the plugin</th></tr>
 *   <tr><td>{@code ElectionStore}</td><td>{@code InMemoryElectionStore}</td><td>{@code LegacyJsonElectionStore}</td></tr>
 *   <tr><td>{@code Eligibility}</td><td>{@code OpenEligibility}</td><td>{@code FactionEligibility}</td></tr>
 *   <tr><td>{@code IdSource}</td><td>{@code RandomUuidIds}</td><td></td></tr>
 *   <tr><td>{@code java.time.Clock} (JDK)</td><td>{@code Clock.systemDefaultZone()}</td><td></td></tr>
 * </table>
 *
 * <p>To add a new kind of store (or roll): write one class implementing the port in
 * {@code adapters/}, make it pass the port's contract test, and pass it in here.
 *
 * <p>Nothing in {@code model}, {@code core} or {@code ports} may depend on Bukkit, the plugin or
 * {@code adapters}; {@code VotingArchitectureTest} enforces it. This package is meant to leave
 * the plugin as a standalone MIT library.
 */
public final class VotingService {

    private VotingService() {
    }

    public static Elections create(ElectionStore store, Eligibility eligibility) {
        return new Elections(store, eligibility, new RandomUuidIds(), Clock.systemDefaultZone());
    }
}
