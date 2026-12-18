package com.campfire.takehome.statement;

import com.campfire.takehome.ledger.DateRange;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
public class IncomeStatementController {

    private final IncomeStatementCalculator calculator;

    public IncomeStatementController(IncomeStatementCalculator calculator) {
        this.calculator = calculator;
    }

    @GetMapping("/income-statement")
    public IncomeStatement incomeStatement(
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate end) {
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("start must not be after end");
        }
        return calculator.calculate(new DateRange(start, end));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<String> missingParameter(MissingServletRequestParameterException e) {
        return badRequest("Missing required parameter: " + e.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<String> malformedParameter(MethodArgumentTypeMismatchException e) {
        return badRequest("Parameter " + e.getName() + " must be a date like 2026-01-31");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> invalidRange(IllegalArgumentException e) {
        return badRequest(e.getMessage());
    }

    private static ResponseEntity<String> badRequest(String message) {
        return ResponseEntity.badRequest().contentType(MediaType.TEXT_PLAIN).body(message);
    }
}
