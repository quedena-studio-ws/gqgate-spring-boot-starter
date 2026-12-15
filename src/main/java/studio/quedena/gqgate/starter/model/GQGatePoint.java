package studio.quedena.gqgate.starter.model;

import java.time.LocalDate;

/** One TIME_SERIES point. */
public record GQGatePoint(LocalDate date, Number value) {
}
