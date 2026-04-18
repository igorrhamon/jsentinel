package io.sentinel.sre.api.status;

import io.sentinel.sre.application.engine.GlobalHealthAggregationService;
import io.sentinel.sre.domain.evaluation.GlobalHealthSnapshot;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/health")
@Produces(MediaType.APPLICATION_JSON)
public class GlobalHealthResource {

    private final GlobalHealthAggregationService aggregationService;

    @Inject
    public GlobalHealthResource(GlobalHealthAggregationService aggregationService) {
        this.aggregationService = aggregationService;
    }

    @GET
    public GlobalHealthSnapshot globalHealth() {
        return aggregationService.currentSnapshot();
    }
}
