package dev.golem.harness.cli;

/**
 * Who started a client. Agents and people share a checkout, and one's {@code down} must not stop another's client.
 * {@code --owner} or {@code HARNESS_OWNER} names an owner; otherwise it is the Claude Code session, or the user.
 */
final class Owner {

    private static String given;

    private Owner() {}

    static void use(String owner) {
        given = owner;
    }

    static String current() {
        if (given != null && !given.isBlank()) return given;
        String named = System.getenv("HARNESS_OWNER");
        if (named != null && !named.isBlank()) return named;
        String session = System.getenv("CLAUDE_CODE_SESSION_ID");
        if (session != null && !session.isBlank()) return "claude-" + session.substring(0, Math.min(8, session.length()));
        return System.getProperty("user.name", "user");
    }
}
