package dansplugins.democracy.voting.core;

import dansplugins.democracy.voting.model.CancelOutcome;
import dansplugins.democracy.voting.model.CastOutcome;
import dansplugins.democracy.voting.model.ChoiceId;
import dansplugins.democracy.voting.model.Election;
import dansplugins.democracy.voting.model.NominationOutcome;
import dansplugins.democracy.voting.model.StartOutcome;
import dansplugins.democracy.voting.model.VoterId;
import dansplugins.democracy.voting.model.WithdrawalOutcome;
import dansplugins.democracy.voting.ports.ElectionStore;
import dansplugins.democracy.voting.ports.Eligibility;
import dansplugins.democracy.voting.ports.IdSource;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * The rules of an election's life: one election per scope at a time, one candidacy per person,
 * one vote per voter, withdrawal only of one's own candidacy, cancellation by an administrator.
 * Every expected refusal comes back as an outcome value; exceptions mean a bug.
 *
 * <p>No I/O of its own: everything outside goes through the ports. Construct it through
 * {@link dansplugins.democracy.voting.VotingService}.
 */
public final class Elections {
    private final ElectionStore store;
    private final Eligibility eligibility;
    private final IdSource ids;
    private final Clock clock;

    public Elections(ElectionStore store, Eligibility eligibility, IdSource ids, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.eligibility = Objects.requireNonNull(eligibility, "eligibility");
        this.ids = Objects.requireNonNull(ids, "ids");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** The election running in the scope, as a read-only snapshot: changing it changes nothing. */
    public Optional<Election> electionIn(String scope) {
        return store.findIn(scope);
    }

    public StartOutcome start(VoterId creator, String scope) {
        if (!eligibility.mayAdminister(creator, scope)) {
            return StartOutcome.NOT_AUTHORISED;
        }
        if (store.findIn(scope).isPresent()) {
            return StartOutcome.ALREADY_RUNNING;
        }
        Election election = new Election(ids.newElectionId(), scope, LocalDateTime.now(clock), creator);
        if (!store.add(election)) {
            return StartOutcome.ALREADY_RUNNING;
        }
        return StartOutcome.STARTED;
    }

    public CancelOutcome cancel(VoterId person, String scope) {
        if (!eligibility.mayAdminister(person, scope)) {
            return CancelOutcome.NOT_AUTHORISED;
        }
        Optional<Election> election = store.findIn(scope);
        if (!election.isPresent()) {
            return CancelOutcome.NO_ELECTION;
        }
        store.remove(election.get());
        return CancelOutcome.CANCELLED;
    }

    /** Puts the person on the ballot. Their choice id is their voter id's value. */
    public NominationOutcome nominate(VoterId person, String scope) {
        Optional<Election> found = store.findIn(scope);
        if (!found.isPresent()) {
            return NominationOutcome.NO_ELECTION;
        }
        Election election = found.get();
        ChoiceId choice = choiceFor(person);
        if (election.hasChoice(choice)) {
            return NominationOutcome.ALREADY_CANDIDATE;
        }
        if (!eligibility.mayStand(person, scope)) {
            return NominationOutcome.NOT_ELIGIBLE;
        }
        election.addChoice(choice);
        store.update(election);
        return NominationOutcome.NOMINATED;
    }

    /** Takes the person off the ballot. The votes they held are discarded; their voters stay recorded as having voted. */
    public WithdrawalOutcome withdraw(VoterId person, String scope) {
        Optional<Election> found = store.findIn(scope);
        if (!found.isPresent() || !found.get().hasChoice(choiceFor(person))) {
            return WithdrawalOutcome.NOT_A_CANDIDATE;
        }
        Election election = found.get();
        election.removeChoice(choiceFor(person));
        store.update(election);
        return WithdrawalOutcome.WITHDRAWN;
    }

    public CastOutcome cast(VoterId voter, String scope, ChoiceId choice) {
        Optional<Election> found = store.findIn(scope);
        if (!found.isPresent()) {
            return CastOutcome.NO_ELECTION;
        }
        Election election = found.get();
        if (election.hasVoted(voter)) {
            return CastOutcome.ALREADY_VOTED;
        }
        if (!election.hasChoice(choice)) {
            return CastOutcome.UNKNOWN_CHOICE;
        }
        if (!eligibility.mayVote(voter, scope)) {
            return CastOutcome.NOT_ELIGIBLE;
        }
        election.recordVote(voter, choice);
        store.update(election);
        return CastOutcome.CAST;
    }

    /** The ballot choice that stands for a person who is a candidate. */
    public static ChoiceId choiceFor(VoterId person) {
        return ChoiceId.of(person.value());
    }
}
