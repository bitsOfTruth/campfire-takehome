package com.campfire.takehome.ledger;

import java.util.List;
import java.util.Set;

/**
 * LedgerRepository backed by a JSON file on the classpath.
 * Design note: the constructor will parse the file eagerly (fail fast at startup, immutable
 * afterwards). The TDD skeleton keeps it trivial so tests fail inside the methods under test.
 */
public class JsonLedgerRepository implements LedgerRepository {

    public static final String DEFAULT_RESOURCE = "data.json";

    private final String resource;

    /** Spring picks this no-arg constructor when several exist. */
    public JsonLedgerRepository() {
        this(DEFAULT_RESOURCE);
    }

    public JsonLedgerRepository(String classpathResource) {
        this.resource = classpathResource;
    }

    @Override
    public CompanyInfo company() {
        throw new UnsupportedOperationException("TDD skeleton");
    }

    @Override
    public List<Account> accounts(Set<AccountType> types) {
        throw new UnsupportedOperationException("TDD skeleton");
    }

    @Override
    public List<PostedLine> postedLines(Set<AccountType> types, DateRange range) {
        throw new UnsupportedOperationException("TDD skeleton");
    }
}
