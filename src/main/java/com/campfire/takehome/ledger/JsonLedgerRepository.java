package com.campfire.takehome.ledger;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;

import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * LedgerRepository backed by a JSON file on the classpath. The file is parsed once, in the
 * constructor, so a broken file fails at startup.
 */
public class JsonLedgerRepository implements LedgerRepository {

    public static final String DEFAULT_RESOURCE = "data.json";

    // JSON shape; field names are matched snake_case by the mapper below.
    private record Line(String account, BigDecimal debit, BigDecimal credit) {}
    private record Entry(LocalDate date, String status, List<Line> lines) {}
    private record JsonAccount(String number, String name, AccountType type, AccountSubtype subtype, boolean isActive) {}
    private record Ledger(String company, String currency, List<JsonAccount> accounts, List<Entry> journalEntries) {}

    private final Ledger ledger;

    /** Spring picks this no-arg constructor when several exist. */
    public JsonLedgerRepository() {
        this(DEFAULT_RESOURCE);
    }

    public JsonLedgerRepository(String classpathResource) {
        // Case-insensitive enums let "operating_revenue" match OPERATING_REVENUE.
        JsonMapper mapper = JsonMapper.builder()
                .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
                .build();
        try (InputStream in = new ClassPathResource(classpathResource).getInputStream()) {
            this.ledger = mapper.readValue(in, Ledger.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public CompanyInfo company() {
        return new CompanyInfo(ledger.company(), ledger.currency());
    }

    @Override
    public List<Account> accounts(Set<AccountType> types) {
        return ledger.accounts().stream()
                .filter(a -> types.contains(a.type()))
                .sorted(Comparator.comparing(JsonAccount::number))
                .map(a -> new Account(a.number(), a.name(), a.type(), a.subtype(), a.isActive()))
                .toList();
    }

    @Override
    public List<PostedLine> postedLines(Set<AccountType> types, DateRange range) {
        Set<String> numbers = accounts(types).stream().map(Account::number).collect(Collectors.toSet());
        return ledger.journalEntries().stream()
                .filter(e -> e.status().equals("posted"))
                .filter(e -> !e.date().isBefore(range.start()) && !e.date().isAfter(range.end()))
                .flatMap(e -> e.lines().stream()
                        .filter(l -> numbers.contains(l.account()))
                        .map(l -> new PostedLine(l.account(), e.date(), l.debit(), l.credit())))
                .toList();
    }
}
