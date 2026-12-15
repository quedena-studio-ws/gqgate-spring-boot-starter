package studio.quedena.gqgate.starter.annotation;

import studio.quedena.gqgate.starter.model.GQGateColumnType;

import java.lang.annotation.*;

/** Exposes a row record component as a column. */
@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateColumn {
    String label();
    GQGateColumnType type() default GQGateColumnType.AUTO;
}
