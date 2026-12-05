package dansplugins.democracy.adapters;

import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Voter;
import dansplugins.democracy.services.StorageService;
import dansplugins.democracy.voting.model.ChoiceId;
import dansplugins.democracy.voting.model.Election;
import dansplugins.democracy.voting.model.ElectionId;
import dansplugins.democracy.voting.model.VoterId;
import dansplugins.democracy.voting.ports.ElectionStore;

import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/**
 * {@link ElectionStore} over the plugin's own records: {@link PersistentData} in memory, saved by
 * {@link StorageService} to {@code elections.json}, {@code candidates.json} and {@code voters.json}
 * after every change, in the format every earlier version wrote. Loading, the load-failure guard
 * and the repair of crash leftovers (#97) stay in {@link StorageService}.
 *
 * <p>Scopes are faction names, compared ignoring case. Ids are UUIDs: an id that is not one is a
 * bug in the caller and throws {@link IllegalArgumentException}. Each change is applied to the
 * existing records in place, so the files list records in the same order as before.
 */
public final class LegacyJsonElectionStore implements ElectionStore {
    private final PersistentData persistentData;
    private final StorageService storageService;

    public LegacyJsonElectionStore(PersistentData persistentData, StorageService storageService) {
        this.persistentData = persistentData;
        this.storageService = storageService;
    }

    @Override
    public Optional<Election> findIn(String scope) {
        dansplugins.democracy.objects.Election record = persistentData.getElectionForFaction(scope);
        return record == null ? Optional.<Election>empty() : Optional.of(toElection(record));
    }

    @Override
    public boolean add(Election election) {
        dansplugins.democracy.objects.Election record = new dansplugins.democracy.objects.Election(
                uuid(election.id().value()), election.createdAt(), uuid(election.createdBy().value()), election.scope());
        if (!persistentData.addElection(record)) {
            return false;
        }
        apply(election, record);
        storageService.save();
        return true;
    }

    @Override
    public void update(Election election) {
        dansplugins.democracy.objects.Election record = persistentData.getElection(uuid(election.id().value()));
        if (record == null) {
            return;
        }
        apply(election, record);
        storageService.save();
    }

    @Override
    public void remove(Election election) {
        dansplugins.democracy.objects.Election record = persistentData.getElection(uuid(election.id().value()));
        if (record == null) {
            return;
        }
        persistentData.removeElection(record);
        storageService.save();
    }

    private Election toElection(dansplugins.democracy.objects.Election record) {
        Election election = new Election(ElectionId.of(record.getUUID().toString()), record.getFactionName(),
                record.getCreationTimestamp(), VoterId.of(record.getCreator().toString()));
        for (UUID candidateUUID : record.getCandidateUUIDs()) {
            election.addChoice(ChoiceId.of(candidateUUID.toString()));
        }
        for (UUID voterUUID : record.getVoterUUIDs()) {
            election.addVoter(VoterId.of(voterUUID.toString()));
        }
        for (UUID candidateUUID : record.getCandidateUUIDs()) {
            Candidate candidate = persistentData.getCandidate(record.getUUID(), candidateUUID);
            if (candidate == null) {
                continue;
            }
            for (UUID voterUUID : candidate.getVoterUUIDs()) {
                election.recordVote(VoterId.of(voterUUID.toString()), ChoiceId.of(candidateUUID.toString()));
            }
        }
        return election;
    }

    /** Brings the election's records in line with the given state, changing only what differs. */
    private void apply(Election election, dansplugins.democracy.objects.Election record) {
        UUID electionUUID = record.getUUID();
        for (UUID candidateUUID : new ArrayList<>(record.getCandidateUUIDs())) {
            if (!election.hasChoice(ChoiceId.of(candidateUUID.toString()))) {
                Candidate candidate = persistentData.getCandidate(electionUUID, candidateUUID);
                if (candidate != null) {
                    persistentData.removeCandidate(candidate);
                }
                record.removeCandidate(candidateUUID);
            }
        }
        for (ChoiceId choice : election.choices()) {
            UUID candidateUUID = uuid(choice.value());
            Candidate candidate = persistentData.getCandidate(electionUUID, candidateUUID);
            if (candidate == null) {
                candidate = new Candidate(candidateUUID, electionUUID);
                persistentData.addCandidate(candidate);
            }
            record.addCandidate(candidateUUID);
            for (VoterId voter : election.votesFor(choice)) {
                candidate.addVoter(uuid(voter.value()));
            }
        }
        for (VoterId voter : election.voters()) {
            UUID voterUUID = uuid(voter.value());
            if (persistentData.getVoter(electionUUID, voterUUID) == null) {
                persistentData.addVoter(new Voter(voterUUID, electionUUID));
            }
            record.addVoter(voterUUID);
        }
    }

    private static UUID uuid(String value) {
        return UUID.fromString(value);
    }
}
