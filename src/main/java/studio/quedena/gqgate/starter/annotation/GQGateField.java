package studio.quedena.gqgate.starter.annotation;

import studio.quedena.gqgate.starter.model.GQGateFieldType;

import java.lang.annotation.*;

/** Exposes an action input record component as a form field. */
@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateField {
    String label();
    GQGateFieldType type() default GQGateFieldType.AUTO;
    boolean required() default true;
    /** ENUM options; Java enums provide their constants automatically. */
    String[] options() default {};
}
