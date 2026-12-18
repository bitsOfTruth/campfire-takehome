package com.campfire.takehome.ledger;

import java.time.LocalDate;

/** Inclusive on both ends. A one-day range (start == end) is valid. */
public record DateRange(LocalDate start, LocalDate end) {}
