package dansplugins.democracy.voting.adapters;

import dansplugins.democracy.voting.model.VoterId;
import dansplugins.democracy.voting.ports.Eligibility;

/** {@link Eligibility} that lets anyone vote, stand and administer: an open poll with no roll. */
public final class OpenEligibility implements Eligibility {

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
        return true;
    }
}
