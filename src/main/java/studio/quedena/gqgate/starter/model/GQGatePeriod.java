package studio.quedena.gqgate.starter.model;

import java.time.LocalDate;

/** Inclusive date range sent by GQ Gate to metrics that declare {@code period = true}. */
public record GQGatePeriod(LocalDate from, LocalDate to) {
    public GQGatePeriod {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("from must be on or before to");
        }
    }
}
