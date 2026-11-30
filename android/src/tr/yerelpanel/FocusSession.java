package tr.yerelpanel;

/** The deadline is persisted so activity recreation does not restart a session. */
final class FocusSession {
    static final long FOCUS = 25 * 60_000L;
    static final long REST = 5 * 60_000L;

    final boolean rest;
    final long deadline;
    final long paused;

    FocusSession(boolean rest, long deadline, long paused) {
        this.rest = rest;
        this.deadline = Math.max(0, deadline);
        this.paused = Math.max(0, Math.min(duration(), paused));
    }

    static FocusSession fresh(boolean rest) {
        return new FocusSession(rest, 0, rest ? REST : FOCUS);
    }

    long duration() { return rest ? REST : FOCUS; }

    long remaining(long now) {
        return deadline == 0 ? paused : Math.max(0, Math.min(duration(), deadline - now));
    }

    FocusSession toggle(long now) {
        long remaining = remaining(now);
        if (deadline != 0 && remaining != 0) return new FocusSession(rest, 0, remaining);
        if (remaining == 0) {
            FocusSession next = fresh(!rest);
            return new FocusSession(next.rest, now + next.duration(), 0);
        }
        return new FocusSession(rest, now + remaining, 0);
    }
}
