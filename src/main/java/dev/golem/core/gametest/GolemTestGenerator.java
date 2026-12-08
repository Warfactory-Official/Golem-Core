package dev.golem.core.gametest;

//? if <1.21.11 {

/*import dev.golem.core.platform.ModEntries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

import java.util.Collection;

/^*
 * The one hook this era offers for tests that are not static annotated methods.
 *
 * <p>Before 1.21.4 a test is discovered by reflection: a {@code @GameTest} method on a registered class.
 * That cannot express a test whose body is a value, as in the 26.1 API. {@code @GameTestGenerator} is the
 * exception: the framework calls it and takes whatever {@code TestFunction}s it returns, so every test
 * {@link GameTests} collected arrives through here.
 *
 * <p>Public with a public constructor: the framework reflects over this class, and Fabric instantiates a
 * {@code fabric-gametest} entrypoint, so a mod can name it there after its own suite class.
 ^/
public final class GolemTestGenerator {

    public GolemTestGenerator() {}

    @GameTestGenerator
    public static Collection<TestFunction> generate() {
        // Fabric calls this from its own main entrypoint, which may run before Golem Core's has declared any suite.
        //? if fabric {
        /^ModEntries.ensureDeclared();
        ^///?}
        return GameTests.pending();
    }
}
*///?}
