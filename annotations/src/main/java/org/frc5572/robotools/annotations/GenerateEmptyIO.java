package org.frc5572.robotools.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Generate a no-op implementation of this IO interface, named {@code <Name>Empty}. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface GenerateEmptyIO {

    /** Parameter types for constructor */
    public Class<?>[] value() default {};

}
