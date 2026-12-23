package dev.golem.harness.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * What a scenario needs, read from its source before any client starts. A node or launch that does not fit reports
 * SKIPPED. Values must be plain literals. Without the annotation a scenario runs on every node of an ordinary launch.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Runs {

    /** Supported nodes, each a node name, a Minecraft version or a loader ("1.21.1-neoforge", "1.20.1", "fabric"). */
    String[] on() default {};

    /** Launch options the client must have, as in {@code up --with}; "!gemrender" means {@code --without gemrender}. */
    String[] with() default {};

    /** Environment variables that must be set for the CLI. */
    String[] env() default {};

    /** Names for {@code matrix --tag} and {@code list --tag}. */
    String[] tags() default {};

    /** Why a matrix leaves this scenario out unless it is named; empty for an ordinary scenario. */
    String manual() default "";

    /** Continues from what the previous scenario left behind, so nothing is reset before it. */
    boolean keepState() default false;
}
