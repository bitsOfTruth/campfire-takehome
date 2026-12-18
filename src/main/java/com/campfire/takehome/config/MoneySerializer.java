package com.campfire.takehome.config;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.boot.jackson.JacksonComponent;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Writes every BigDecimal as a JSON string with exactly two decimals, e.g. "3000.00".
 * UNNECESSARY makes it throw rather than silently round if an amount ever has more precision.
 */
@JacksonComponent
public class MoneySerializer extends ValueSerializer<BigDecimal> {

    @Override
    public void serialize(BigDecimal value, JsonGenerator gen, SerializationContext ctxt) {
        gen.writeString(value.setScale(2, RoundingMode.UNNECESSARY).toPlainString());
    }
}
