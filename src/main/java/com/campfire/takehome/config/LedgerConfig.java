package com.campfire.takehome.config;

import com.campfire.takehome.ledger.JsonLedgerRepository;
import com.campfire.takehome.ledger.LedgerRepository;
import com.campfire.takehome.statement.IncomeStatementCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the domain classes, which stay free of Spring annotations. */
@Configuration
public class LedgerConfig {

    @Bean
    LedgerRepository ledgerRepository() {
        return new JsonLedgerRepository();
    }

    @Bean
    IncomeStatementCalculator incomeStatementCalculator(LedgerRepository ledger) {
        return new IncomeStatementCalculator(ledger);
    }
}
