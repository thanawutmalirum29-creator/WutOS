package dev.wut.os;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Dispatch policy for an optional, separate cloud client. This module has no
 * network transport. Callers must bind a Request to one immutable operation.
 */
public final class CloudPolicy {
    private CloudPolicy() {}

    public enum Capability { BROWSER, APPLICATION, REMOTE_DESKTOP, FILE_TRANSFER }
    public enum Route { LOCAL, UNAVAILABLE, NEEDS_CONSENT, REMOTE, DENIED }

    /** A session object is replaced whenever an endpoint, account or permission changes. */
    public static final class Session {
        public final String provider;
        private final Set<Capability> supported;

        public Session(String provider, EnumSet<Capability> capabilities) {
            if (provider == null || provider.trim().isEmpty()) throw new IllegalArgumentException();
            this.provider = provider;
            this.supported = Collections.unmodifiableSet(capabilities.clone());
        }
    }

    public static final class Request {
        private static final long CONSENT_MS = 60_000L;
        public final Capability capability;
        public final Session destination;
        private long approvedAt = -1L;
        private boolean closed;

        private Request(Capability capability, Session destination) {
            if (capability == null) throw new IllegalArgumentException();
            this.capability = capability;
            this.destination = destination;
        }

        public static Request local(Capability capability) {
            return new Request(capability, null);
        }

        public static Request remote(Capability capability, Session destination) {
            if (destination == null) throw new IllegalArgumentException();
            return new Request(capability, destination);
        }

        /** Call only after the user approves this exact operation on this session. */
        public synchronized void approve(long elapsedMillis) {
            if (closed || destination == null || approvedAt >= 0 || elapsedMillis < 0
                    || !destination.supported.contains(capability)) throw new IllegalStateException();
            approvedAt = elapsedMillis;
        }

        public synchronized void cancel() { closed = true; }

        /** Supplies at most one REMOTE decision. Use Android elapsedRealtime for both times. */
        public synchronized Route claim(Session active, long elapsedMillis) {
            if (closed) return Route.DENIED;
            if (destination == null) return Route.LOCAL;
            if (destination != active || !destination.supported.contains(capability)) {
                closed = true;
                return Route.UNAVAILABLE;
            }
            if (approvedAt < 0) return Route.NEEDS_CONSENT;
            closed = true;
            return elapsedMillis >= approvedAt && elapsedMillis - approvedAt < CONSENT_MS
                    ? Route.REMOTE : Route.DENIED;
        }
    }
}
