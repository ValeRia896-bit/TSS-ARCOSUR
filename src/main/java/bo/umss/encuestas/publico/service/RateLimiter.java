package bo.umss.encuestas.publico.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/** Límite simple por IP (en memoria) contra envíos masivos. */
@Component
public class RateLimiter {
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final int perHour;

    public RateLimiter(@Value("${app.rate-limit-per-hour:15}") int perHour) { this.perHour = perHour; }

    public boolean allow(String key) {
        long now = System.currentTimeMillis(), cutoff = now - 3_600_000L;
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
            if (q.size() >= perHour) return false;
            q.addLast(now);
            return true;
        }
    }
}
