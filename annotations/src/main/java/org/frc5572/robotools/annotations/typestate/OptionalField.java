package org.frc5572.robotools.annotations.typestate;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks this parameter as optional. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.PARAMETER)
public @interface OptionalField {

    /** Stringified java expression used when this parameter is not specified. */
    public String value();

    /** Alternative build methods. */
    public AltMethod[] alt() default {};

}
