package com.campfire.takehome.ledger;

import java.util.List;
import java.util.Set;

/**
 * Source of ledger data. Implementations (JSON file now, a database possibly later) must honor:
 * only entries with status "posted" are ever returned (draft and void are excluded), and inactive
 * accounts are included. The contract suite in the tests is what makes adapters interchangeable.
 */
public interface LedgerRepository {

    CompanyInfo company();

    /** Every account whose type is in {@code types}, sorted by account number. Includes inactive ones. */
    List<Account> accounts(Set<AccountType> types);

    /** Posted lines on accounts of the given types, with entry date inside {@code range} (inclusive). */
    List<PostedLine> postedLines(Set<AccountType> types, DateRange range);
}
