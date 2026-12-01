package org.frc5572.robotools.annotations.typestate;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Alternative builder step. Only used as a member of {@code @RequiredField} or
 * {@code @OptionalField}.
 */
@Retention(RetentionPolicy.CLASS)
@Target({})
public @interface AltMethod {

    /** The alternative parameter type. */
    public Class<?> type();

    /** If specified, this parameter name is used instead of the constructor parameter name. */
    public String parameter_name() default "";

    /** Stringified java expression converting the alternative type into the actual type. */
    public String value();

}
