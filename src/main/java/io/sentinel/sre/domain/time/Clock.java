package io.sentinel.sre.domain.time;

import java.time.Instant;

public interface Clock {
    Instant now();
}
