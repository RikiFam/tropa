package local.tropa.hike;

/** Prefer the power-aware Wear OS provider, force local GPS when disconnected. */
final class Source {
    boolean nearby = true;
    long lastFused = -1;
    final long since;
    Source(long since) { this.since = since; }
    boolean gpsRequired(long now) {
        return !nearby || now - Math.max(lastFused,since) > 12_000;
    }
}
