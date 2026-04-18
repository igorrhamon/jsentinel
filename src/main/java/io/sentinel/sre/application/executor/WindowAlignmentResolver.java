package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.window.WindowBoundary;
import io.sentinel.sre.domain.model.MetricSnapshot;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class WindowAlignmentResolver {

    public boolean isAligned(WindowBoundary boundary, MetricSnapshot snapshot) {
        if (snapshot == null || snapshot.actualStart() == null || snapshot.actualEnd() == null) {
            return true;
        }
        return !snapshot.actualEnd().isBefore(boundary.requiredStart())
                && !snapshot.actualStart().isAfter(boundary.requiredEnd());
    }
}
