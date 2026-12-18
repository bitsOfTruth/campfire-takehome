package com.campfire.takehome.ledger;

public record Account(String number, String name, AccountType type, AccountSubtype subtype, boolean active) {}
