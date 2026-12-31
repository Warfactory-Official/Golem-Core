package dev.golem.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ChunkPollingTest {

    @Test
    void busyQueueYieldsToServer() {
        AtomicInteger tasks = new AtomicInteger();
        assertFalse(Chunks.pollUntil(() -> tasks.incrementAndGet() <= 10000, () -> false));
        assertEquals(64, tasks.get());
    }

    @Test
    void stopsAtCompletionIncludingBatchBoundary() {
        for (int target : new int[]{0, 3, 64}) {
            AtomicInteger tasks = new AtomicInteger();
            assertTrue(Chunks.pollUntil(() -> {
                tasks.incrementAndGet();
                return true;
            }, () -> tasks.get() == target));
            assertEquals(target, tasks.get());
        }
    }

    @Test
    void checksCompletionAfterEmptyPoll() {
        AtomicInteger polls = new AtomicInteger();
        assertTrue(Chunks.pollUntil(() -> {
            polls.incrementAndGet();
            return false;
        }, () -> polls.get() > 0));
        assertEquals(1, polls.get());
    }
}
