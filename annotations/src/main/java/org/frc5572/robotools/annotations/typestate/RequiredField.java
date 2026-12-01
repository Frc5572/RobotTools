package org.frc5572.robotools.annotations.typestate;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Field required to be specified before finishing. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.PARAMETER)
public @interface RequiredField {

    /** Alternative build methods. */
    public AltMethod[] alt() default {};
}
