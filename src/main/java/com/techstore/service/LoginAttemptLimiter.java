package com.techstore.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class LoginAttemptLimiter {
    private static final int MAX_ENTRIES = 10_000;
    private final int maxAttempts;
    private final Duration window;
    private final Duration blockDuration;
    private final Clock clock;
    private final Map<String, Attempt> attempts = new HashMap<>();

    public LoginAttemptLimiter() {
        this(5, Duration.ofMinutes(15), Duration.ofMinutes(15), Clock.systemUTC());
    }

    public LoginAttemptLimiter(int maxAttempts, Duration window, Duration blockDuration, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.blockDuration = blockDuration;
        this.clock = clock;
    }

    public synchronized boolean bloqueado(String key) {
        Attempt attempt = attempts.get(key);
        if (attempt == null) {
            return false;
        }
        Instant now = clock.instant();
        if (attempt.bloqueadoHasta() != null && now.isBefore(attempt.bloqueadoHasta())) {
            return true;
        }
        if (!now.isBefore(attempt.inicioVentana().plus(window))) {
            attempts.remove(key);
        }
        return false;
    }

    public synchronized void registrarFallo(String key) {
        Instant now = clock.instant();
        Attempt actual = attempts.get(key);
        if (actual == null || !now.isBefore(actual.inicioVentana().plus(window))) {
            actual = new Attempt(0, now, null);
        }
        Instant bloqueadoHasta = actual.fallos() + 1 >= maxAttempts ? now.plus(blockDuration) : null;
        if (attempts.size() >= MAX_ENTRIES && !attempts.containsKey(key)) {
            attempts.keySet().stream().findFirst().ifPresent(attempts::remove);
        }
        attempts.put(key, new Attempt(actual.fallos() + 1, actual.inicioVentana(), bloqueadoHasta));
    }

    public synchronized void limpiar(String key) {
        attempts.remove(key);
    }

    private record Attempt(int fallos, Instant inicioVentana, Instant bloqueadoHasta) {
    }
}