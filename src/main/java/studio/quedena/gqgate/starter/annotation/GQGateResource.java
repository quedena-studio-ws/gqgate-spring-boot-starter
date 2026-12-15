package studio.quedena.gqgate.starter.annotation;

import java.lang.annotation.*;

/** Marks a bean as an administrative resource; it holds one {@link GQGateList} method and its {@link GQGateAction} methods. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateResource {
    String id();
    String title();
    String subtitle() default "";
    int order() default 0;
}
