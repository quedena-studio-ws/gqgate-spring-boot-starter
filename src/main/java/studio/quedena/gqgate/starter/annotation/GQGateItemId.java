package studio.quedena.gqgate.starter.annotation;

import java.lang.annotation.*;

/** Receives the record identifier of an ITEM action. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface GQGateItemId {
}
