package studio.quedena.gqgate.starter.annotation;

import java.lang.annotation.*;

/**
 * Shows an ITEM action only for rows whose {@link #column()} value (as text) is one of {@link #values()}, for example
 * {@code @GQGateWhen(column = "status", values = "Activo")}. It is a presentation hint for GQ Gate; the application
 * still validates the action and should keep it naturally idempotent. An empty column means "always available".
 */
@Target({})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateWhen {
    String column();

    String[] values() default {};
}
