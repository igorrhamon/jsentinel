package io.sentinel.sre.api.status;

import io.sentinel.sre.application.engine.GlobalHealthAggregationService;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.sentinel.sre.application.alert.ErrorBudgetAlertService;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.GlobalHealthSnapshot;
import io.sentinel.sre.domain.evaluation.ServiceHealthSummary;
import io.sentinel.sre.domain.policy.enums.SliType;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Path("/api/v1/error-budget")
@Produces(MediaType.APPLICATION_JSON)
public class ErrorBudgetResource {

    private final GlobalHealthAggregationService aggregationService;
    private final SentinelMetrics sentinelMetrics;
    private final ErrorBudgetAlertService alertService;
    private final io.sentinel.sre.application.alert.ErrorBudgetHistoryStore historyStore;

    @Inject
    public ErrorBudgetResource(GlobalHealthAggregationService aggregationService, SentinelMetrics sentinelMetrics, ErrorBudgetAlertService alertService, io.sentinel.sre.application.alert.ErrorBudgetHistoryStore historyStore) {
        this.aggregationService = aggregationService;
        this.sentinelMetrics = sentinelMetrics;
        this.alertService = alertService;
        this.historyStore = historyStore;
    }

    @GET
    public ErrorBudgetSnapshot snapshot() {
        GlobalHealthSnapshot snapshot = aggregationService.currentSnapshot();
        List<ServiceBudget> services = new ArrayList<>();

        for (ServiceHealthSummary service : snapshot.services()) {
                List<SliBudget> sliBudgets = service.sliResults().stream()
                    .map(r -> computeSliBudget(r, service.serviceName()))
                    .collect(Collectors.toList());

            // aggregate: average of valid percents
            double sum = 0.0;
            int count = 0;
            for (SliBudget b : sliBudgets) {
                if (b.percentUsed != null && !b.percentUsed.isNaN() && !b.percentUsed.isInfinite()) {
                    sum += b.percentUsed;
                    count++;
                }
            }
            Double servicePercent = count == 0 ? Double.NaN : (sum / count);

            // update metrics
            for (SliBudget b : sliBudgets) {
                sentinelMetrics.setSliErrorBudgetPercent(b.policyId, service.serviceName(), b.sliId, b.percentUsed);
                // store history sample
                historyStore.addSample(b.policyId, service.serviceName(), b.sliId, snapshot.snapshotTimestamp(), b.percentUsed);
            }
            sentinelMetrics.setServiceErrorBudgetPercent(service.serviceName(), servicePercent);

            services.add(new ServiceBudget(service.serviceName(), servicePercent, sliBudgets));
        }

        ErrorBudgetSnapshot s = new ErrorBudgetSnapshot(snapshot.snapshotTimestamp(), services);
        // evaluate budgets and dispatch automatic alerts (if thresholds crossed)
        try {
            alertService.evaluateAndAlert(s);
        } catch (Exception ignored) {
        }
        return s;
    }

    private SliBudget computeSliBudget(EvaluationResult r, String serviceName) {
        Double percentUsed = Double.NaN;
        String label = "—";
        Double infoThreshold = null;
        Double warningThreshold = null;
        Double criticalThreshold = null;
        try {
            Double measured = r.measuredValue();
            double target = r.targetValue();
            SliType type = r.sliType();
            Instant ws = r.windowStart();
            Instant we = r.windowEnd();
            double windowSec = Double.NaN;
            if (ws != null && we != null) {
                windowSec = Math.max(1.0, Duration.between(ws, we).toSeconds());
            }

            if (type == SliType.AVAILABILITY) {
                if (measured != null && !measured.isNaN() && !Double.isNaN(windowSec)) {
                    double allowed = (1.0 - target) * windowSec;
                    double actual = (1.0 - measured) * windowSec;
                    if (allowed <= 0) {
                        percentUsed = actual > 0 ? Double.POSITIVE_INFINITY : 0.0;
                        label = String.format("%2.2f min down", actual / 60.0);
                    } else {
                        percentUsed = (actual / allowed) * 100.0;
                        label = String.format("%2.2f min left", Math.max(0.0, (allowed - actual) / 60.0));
                    }
                }
            } else {
                if (measured != null && !measured.isNaN() && target > 0) {
                    percentUsed = (measured / target) * 100.0;
                    label = String.format("%2.1f%% left", Math.max(0.0, (1.0 - (measured / target)) * 100.0));
                }
            }
        } catch (Exception e) {
            // ignore and return NaN
        }

        // fetch thresholds from policy (if present)
        try {
            ErrorBudgetAlertService.Thresholds t = alertService.getThresholds(r.policyId(), serviceName, r.sliId());
            if (t != null) {
                infoThreshold = t.info();
                warningThreshold = t.warning();
                criticalThreshold = t.critical();
            }
        } catch (Exception ignored) {
        }

        return new SliBudget(r.policyId(), r.sliId(), percentUsed, label, infoThreshold, warningThreshold, criticalThreshold);
    }

    public static record ErrorBudgetSnapshot(Instant snapshotTimestamp, List<ServiceBudget> services) {
    }

    public static record ServiceBudget(String serviceName, Double percentUsed, List<SliBudget> slis) {
    }

    public static record SliBudget(String policyId, String sliId, Double percentUsed, String label,
                                    Double infoThresholdPercent, Double warningThresholdPercent, Double criticalThresholdPercent) {
    }
}
