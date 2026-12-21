package dev.golem.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RegionsTest {

    @AfterEach
    void isolate() {
        Regions.clearTasksForTest();
    }

    @Test
    void hostLessIsInlineAndExclusive() {
        assertFalse(Regions.hosted());
        assertFalse(Regions.onRegionThread());
        assertTrue(Regions.inExclusive());
        Regions.assertMainOrExclusive("x");
        List<String> log = new ArrayList<>();
        Regions.onOwner(null, null, () -> log.add("inline"));
        Regions.quiesced(() -> log.add("quiesced"));
        assertEquals(List.of("inline", "quiesced"), log);
        assertTrue(Regions.runsInline(null, null));
    }

    @Test
    void hostLessRunsEveryTaskEveryTickIgnoringDueAndIdle() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> log.add("a"), () -> false, () -> log.add("a-idle"));
        Regions.addTask(() -> log.add("b"), () -> {
            throw new IllegalStateException("due must not be polled host-less");
        }, () -> log.add("b-idle"));
        Regions.drive();
        Regions.drive();
        assertEquals(List.of("a", "b", "a", "b"), log);
    }

    @Test
    void hostLessFailurePropagatesLikeAPlainListener() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> log.add("a"));
        Regions.addTask(() -> {
            log.add("b");
            throw new IllegalStateException("boom");
        });
        Regions.addTask(() -> log.add("c"));
        assertThrows(IllegalStateException.class, Regions::drive);
        assertEquals(List.of("a", "b"), log);
        assertFalse(Regions.exclusiveFlag());
    }

    @Test
    void gatedRunsTasksInRegistrationOrderInsideTheWindow() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> log.add("a" + Regions.exclusiveFlag()));
        Regions.addTask(() -> log.add("b" + Regions.exclusiveFlag()));
        Regions.driveGated(() -> log.add("quiesce"));
        assertEquals(List.of("quiesce", "atrue", "btrue"), log);
        assertFalse(Regions.exclusiveFlag());
    }

    @Test
    void gatedFailureClosesTheWindowAndPropagates() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> {
            log.add("a");
            throw new IllegalStateException("boom");
        });
        Regions.addTask(() -> log.add("b"));
        assertThrows(IllegalStateException.class, () -> Regions.driveGated(() -> {}));
        assertEquals(List.of("a"), log);
        assertFalse(Regions.exclusiveFlag());
    }

    @Test
    void dueGatesTasksAndIdleRunsOncePerSkippedTick() {
        List<String> log = new ArrayList<>();
        boolean[] due = {false, false};
        Regions.addTask(() -> log.add("a"), () -> due[0], () -> log.add("a-idle"));
        Regions.addTask(() -> log.add("b"), () -> due[1], () -> log.add("b-idle"));
        Regions.driveGated(() -> log.add("quiesce"));
        assertEquals(List.of("a-idle", "b-idle"), log);
        log.clear();
        due[1] = true;
        Regions.driveGated(() -> log.add("quiesce"));
        assertEquals(List.of("quiesce", "a-idle", "b"), log);
    }

    @Test
    void dueIsRepolledAtTheTasksTurn() {
        List<String> log = new ArrayList<>();
        boolean[] later = {false};
        Regions.addTask(() -> {
            log.add("first");
            later[0] = true;
        }, () -> true, () -> {});
        Regions.addTask(() -> log.add("second"), () -> later[0], () -> log.add("second-idle"));
        Regions.driveGated(() -> {});
        assertEquals(List.of("first", "second"), log);
        assertFalse(Regions.exclusiveFlag());
    }
}
