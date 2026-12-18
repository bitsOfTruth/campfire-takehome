package com.campfire.takehome.ledger;

class JsonLedgerRepositoryTest extends LedgerRepositoryContract {

    @Override
    protected LedgerRepository repository() {
        return new JsonLedgerRepository();
    }
}
