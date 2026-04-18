package io.sentinel.sre.infrastructure.scheduler;

import io.sentinel.sre.domain.time.Clock;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

@ApplicationScoped
public class EvaluationScheduler {

    private static final Logger LOG = Logger.getLogger(EvaluationScheduler.class);

    private final Clock clock;

    @Inject
    public EvaluationScheduler(Clock clock) {
        this.clock = clock;
    }

    @io.quarkus.scheduler.Scheduled(every = "{sentinel.evaluation.default-interval:60s}")
    void runEvaluationTick() {
        LOG.infov("Evaluation scheduler tick at {0}", clock.now());
    }
}
