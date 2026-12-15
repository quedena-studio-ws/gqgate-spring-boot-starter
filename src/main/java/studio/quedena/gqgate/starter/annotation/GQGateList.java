package studio.quedena.gqgate.starter.annotation;

import java.lang.annotation.*;

/**
 * Lists a resource: the method takes a {@code GQGateQuery} and returns a {@code GQGatePage} of records whose
 * components annotated with {@link GQGateColumn} are the columns; {@link #idComponent()} names the row identifier.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateList {
    Class<? extends Record> row();
    String idComponent() default "id";
    boolean searchable() default false;
}
