package io.sentinel.sre.api.status;

import io.sentinel.sre.application.engine.GlobalHealthAggregationService;
import io.sentinel.sre.domain.evaluation.ServiceHealthSummary;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/health")
@Produces(MediaType.APPLICATION_JSON)
public class ServiceStatusResource {

    private final GlobalHealthAggregationService aggregationService;

    @Inject
    public ServiceStatusResource(GlobalHealthAggregationService aggregationService) {
        this.aggregationService = aggregationService;
    }

    @GET
    @Path("/{serviceName}")
    public ServiceHealthSummary serviceHealth(@PathParam("serviceName") String serviceName) {
        return aggregationService.serviceSnapshot(serviceName)
                .orElseThrow(() -> new NotFoundException("No active policy references service '" + serviceName + "'"));
    }
}
