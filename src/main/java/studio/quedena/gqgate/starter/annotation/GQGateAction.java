package studio.quedena.gqgate.starter.annotation;

import studio.quedena.gqgate.starter.model.GQGateActionScope;

import java.lang.annotation.*;

/**
 * Declares an action of the enclosing {@link GQGateResource}. Allowed parameters: one input record whose components
 * are annotated with {@link GQGateField}, a {@link GQGateItemId} String (required for ITEM scope) and a
 * {@code GQGateOperator}. Returns void, a String message or a {@code GQGateActionResult}. The application validates
 * its own rules and should keep the action naturally idempotent.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateAction {
    String id();
    String title();
    GQGateActionScope scope() default GQGateActionScope.ITEM;
    boolean danger() default false;
    /** Text GQ Gate shows before sending a dangerous action. */
    String confirmation() default "";
    /** ITEM actions only: rows on which GQ Gate offers the action, e.g. activate only on inactive records. */
    GQGateWhen availableWhen() default @GQGateWhen(column = "");
    int order() default 0;
}
