package dev.golem.harness.api;

import java.util.List;

/**
 * What the server made of a slash command. {@code checked} is false when nobody could tell: a client-only command, a
 * dedicated server, or a server too busy to answer. {@code keys} are the translation keys of the error messages.
 */
public record CommandResult(String command, boolean checked, List<String> keys, String message) {

    /** Vanilla's answers to a command that found nothing left to change. */
    private static final List<String> NOTHING_TO_DO = List.of("commands.fill.failed", "commands.setblock.failed",
            "clear.failed", "commands.forceload.added.failure", "commands.forceload.removed.failure",
            "commands.effect.clear.everything.failed", "commands.effect.clear.specific.failed", "commands.data.merge.failed", "commands.difficulty.failure",
            "commands.tag.add.failed", "commands.tag.remove.failed", "commands.team.add.duplicate",
            "commands.gamerule.not_set", "commands.fillbiome.no_changes",
            "commands.tick.sprint.stop.fail", "commands.tick.step.stop.fail");

    public boolean failed() {
        return !keys.isEmpty() || !message.isEmpty();
    }

    /** The command failed only because the world already was as asked, such as a {@code kill} that found nobody. */
    public boolean nothingToDo() {
        if (!failed()) return false;
        String key = keys.isEmpty() ? "" : keys.get(0);
        if (command.contains("kill ") && key.startsWith("argument.entity.notfound")) return true;
        if (key.startsWith("commands.advancement.") && key.endsWith(".failure")) return true;
        if (key.startsWith("commands.") && key.contains(".already")) return true;
        return NOTHING_TO_DO.stream().anyMatch(key::startsWith);
    }

    @Override
    public String toString() {
        return "/" + command + ": " + (failed() ? message : checked ? "ok" : "not checked");
    }
}
