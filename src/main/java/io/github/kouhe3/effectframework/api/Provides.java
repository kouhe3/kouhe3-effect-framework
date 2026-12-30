package io.github.kouhe3.effectframework.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Provides {
    String slot();

    String target();

    SlotMode mode();

    /** Contracts this provider depends on; missing providers are rejected before launch. */
    String[] needs() default {};

    /** Contracts this provider guarantees to other providers. */
    String[] provides() default {};

    /** Contracts this provider cannot coexist with; any provider offering one is rejected. */
    String[] forbids() default {};

    /**
     * Explicit order for {@link SlotMode#CHAIN}: smaller values run first. Must be set for
     * CHAIN providers and must not be set for other modes.
     */
    int order() default Integer.MIN_VALUE;

    /** Contract scope; unqualified contract keys in this provider use this scope. */
    String scope() default "global";

    /** Contract version; unqualified contract keys in this provider use this version. */
    int version() default 1;
}
