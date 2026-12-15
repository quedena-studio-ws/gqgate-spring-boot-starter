package studio.quedena.gqgate.starter.annotation;

import studio.quedena.gqgate.starter.model.GQGateUnit;
import studio.quedena.gqgate.starter.model.GQGateWidget;

import java.lang.annotation.*;

/**
 * Declares an aggregated metric. The method may take a {@code GQGatePeriod} parameter only when
 * {@link #period()} is true, and returns per widget: KPI a {@code Number}, TIME_SERIES a
 * {@code List<GQGatePoint>}, BREAKDOWN a {@code List<GQGateSlice>} and TABLE a {@code GQGateTable}.
 * Metrics must never contain end-user personal data.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateMetric {
    String id();
    String title();
    String subtitle() default "";
    String section() default "";
    GQGateWidget widget();
    GQGateUnit unit() default GQGateUnit.COUNT;
    /** ISO 4217 code, required when unit is CURRENCY. */
    String currency() default "";
    boolean period() default false;
    int order() default 0;
}
