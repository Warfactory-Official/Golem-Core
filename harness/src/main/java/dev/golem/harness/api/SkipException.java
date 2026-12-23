package dev.golem.harness.api;

/** Ends a scenario that does not apply here; the runner reports SKIPPED with the reason. */
public final class SkipException extends RuntimeException {

    public SkipException(String reason) {
        super(reason);
    }
}
