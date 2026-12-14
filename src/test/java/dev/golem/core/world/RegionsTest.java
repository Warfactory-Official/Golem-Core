package dev.golem.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertEquals(List.of("inline"), log);
    }

    @Test
    void driverRunsTasksInRegistrationOrderAndSurvivesFailure() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> log.add("a"));
        Regions.addTask(() -> {
            log.add("b");
            throw new IllegalStateException("boom");
        });
        Regions.addTask(() -> log.add("c"));
        Regions.drive();
        assertEquals(List.of("a", "b", "c"), log);
        assertFalse(Regions.exclusiveFlag());
    }

    @Test
    void dueGatesTasksAndIdleRunsOncePerSkippedTick() {
        List<String> log = new ArrayList<>();
        boolean[] due = {false, false};
        Regions.addTask(() -> log.add("a"), () -> due[0], () -> log.add("a-idle"));
        Regions.addTask(() -> log.add("b"), () -> due[1], () -> log.add("b-idle"));
        Regions.drive();
        assertEquals(List.of("a-idle", "b-idle"), log);
        log.clear();
        due[1] = true;
        Regions.drive();
        assertEquals(List.of("a-idle", "b"), log);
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
        Regions.drive();
        assertEquals(List.of("first", "second"), log);
        assertFalse(Regions.exclusiveFlag());
    }

    @Test
    void failingDueRunsTheTask() {
        List<String> log = new ArrayList<>();
        Regions.addTask(() -> log.add("ran"), () -> {
            throw new IllegalStateException("boom");
        }, () -> log.add("idle"));
        Regions.drive();
        assertEquals(List.of("ran"), log);
    }
}
