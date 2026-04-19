package io.sentinel.sre.api.status;

import io.sentinel.sre.application.alert.ErrorBudgetHistoryStore;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/v1/error-budget/history")
@Produces(MediaType.APPLICATION_JSON)
public class ErrorBudgetHistoryResource {

    private final ErrorBudgetHistoryStore store;

    @Inject
    public ErrorBudgetHistoryResource(ErrorBudgetHistoryStore store) {
        this.store = store;
    }

    @GET
    public List<HistorySample> history(@QueryParam("policyId") String policyId,
                                       @QueryParam("serviceName") String serviceName,
                                       @QueryParam("sliId") String sliId,
                                       @QueryParam("samples") @DefaultValue("120") int samples) {
        List<ErrorBudgetHistoryStore.Sample> list = store.getSamples(policyId, serviceName, sliId, samples);
        return list.stream().map(s -> new HistorySample(s.timestamp(), s.percentUsed())).collect(Collectors.toList());
    }

    public static record HistorySample(Instant timestamp, Double percentUsed) {}
}
