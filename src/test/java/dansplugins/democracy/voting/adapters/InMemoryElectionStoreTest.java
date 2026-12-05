package dansplugins.democracy.voting.adapters;

import dansplugins.democracy.voting.ElectionStoreContract;
import dansplugins.democracy.voting.ports.ElectionStore;

class InMemoryElectionStoreTest extends ElectionStoreContract {

    @Override
    protected ElectionStore newStore() {
        return new InMemoryElectionStore();
    }
}
