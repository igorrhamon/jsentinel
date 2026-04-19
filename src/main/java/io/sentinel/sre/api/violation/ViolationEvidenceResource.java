package io.sentinel.sre.api.violation;

import io.sentinel.sre.application.violation.SloViolationAgent;
import io.sentinel.sre.domain.time.Clock;
import io.sentinel.sre.domain.violation.ViolationEvidence;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

@Path("/api/v1/violations")
@Produces(MediaType.APPLICATION_JSON)
public class ViolationEvidenceResource {

    private final SloViolationAgent agent;
    private final Clock clock;

    @Inject
    public ViolationEvidenceResource(SloViolationAgent agent, Clock clock) {
        this.agent = agent;
        this.clock = clock;
    }

    @GET
    public List<ViolationEvidence> violations() {
        return agent.analyzeAll(clock.now());
    }
}
