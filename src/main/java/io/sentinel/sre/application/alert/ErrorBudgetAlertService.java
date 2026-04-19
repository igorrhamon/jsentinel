package io.sentinel.sre.application.alert;

import io.sentinel.sre.api.status.ErrorBudgetResource;
import io.sentinel.sre.domain.policy.RateLimit;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.Optional;
import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.domain.policy.AlertRule;
import io.sentinel.sre.domain.policy.SliDefinition;

@ApplicationScoped
public class ErrorBudgetAlertService {

    private static final long DEFAULT_SUPPRESSION_SECONDS = 300; // 5m
    private static final RateLimit DEFAULT_RATE_LIMIT = new RateLimit(3, 3600); // 3 per hour

    private final AlertDeduplicator deduplicator;
    private final AlertRateLimiter rateLimiter;
    private final Instance<io.sentinel.sre.application.alert.AlertDispatcher> dispatchers;
    private final SentinelMetrics sentinelMetrics;
    private final PolicyRegistry policyRegistry;

    @Inject
    public ErrorBudgetAlertService(AlertDeduplicator deduplicator,
                                   AlertRateLimiter rateLimiter,
                                   Instance<io.sentinel.sre.application.alert.AlertDispatcher> dispatchers,
                                   SentinelMetrics sentinelMetrics,
                                   PolicyRegistry policyRegistry) {
        this.deduplicator = deduplicator;
        this.rateLimiter = rateLimiter;
        this.dispatchers = dispatchers;
        this.sentinelMetrics = sentinelMetrics;
        this.policyRegistry = policyRegistry;
    }

    public void evaluateAndAlert(ErrorBudgetResource.ErrorBudgetSnapshot snapshot) {
        if (snapshot == null || snapshot.services() == null) return;

        Instant now = Instant.now();

        for (ErrorBudgetResource.ServiceBudget svc : snapshot.services()) {
            String serviceName = svc.serviceName();
            if (svc.slis() == null) continue;
            for (ErrorBudgetResource.SliBudget sli : svc.slis()) {
                Double pct = sli.percentUsed();
                if (pct == null || pct.isNaN() || pct.isInfinite()) continue;

                // determine per-policy thresholds if available
                AlertRule rule = findAlertRuleFor(sli.policyId(), serviceName, sli.sliId());
                AlertSeverity sev = severityFor(pct, rule);
                if (sev == null) continue;

                String dedupKey = "errorbudget|policy=" + sli.policyId() + "|service=" + serviceName + "|sli=" + sli.sliId() + "|sev=" + sev.name();

                if (deduplicator.isSuppressed(dedupKey, now)) {
                    sentinelMetrics.incrementAlertSuppressed(sli.policyId(), "webhook-default", sev.name().toLowerCase());
                    continue;
                }

                if (!rateLimiter.allow(dedupKey, now, DEFAULT_RATE_LIMIT)) {
                    sentinelMetrics.incrementAlertSuppressed(sli.policyId(), "webhook-default", sev.name().toLowerCase());
                    continue;
                }

                // dispatch alert via first available dispatcher
                Optional<io.sentinel.sre.application.alert.AlertDispatcher> d = dispatchers.stream().findFirst();
                if (d.isPresent()) {
                    // create a minimal AlertPayload: policyVersion unknown here
                    io.sentinel.sre.application.alert.AlertPayload payload = new io.sentinel.sre.application.alert.AlertPayload(
                            sli.policyId(),
                            "unknown",
                            serviceName,
                            sli.sliId(),
                            sev,
                            Double.isFinite(sli.percentUsed()) ? sli.percentUsed() : Double.NaN,
                            Double.NaN,
                            null,
                            null,
                            dedupKey
                    );
                    d.get().dispatch(payload);
                    deduplicator.recordDispatch(dedupKey, null, now, DEFAULT_SUPPRESSION_SECONDS);
                    sentinelMetrics.incrementAlertDispatched(sli.policyId(), d.get().channelId(), sev.name().toLowerCase());
                }
            }
        }
    }

    public Thresholds getThresholds(String policyId, String serviceName, String sliId) {
        AlertRule rule = findAlertRuleFor(policyId, serviceName, sliId);
        if (rule == null) return new Thresholds(null, null, null);
        return new Thresholds(rule.infoThresholdPercent(), rule.warningThresholdPercent(), rule.criticalThresholdPercent());
    }

    public static record Thresholds(Double info, Double warning, Double critical) {}

    private AlertSeverity severityFor(Double percentUsed, AlertRule rule) {
        if (percentUsed == null || percentUsed.isNaN() || percentUsed.isInfinite()) return null;
        // use per-rule thresholds when present
        if (rule != null) {
            Double crit = rule.criticalThresholdPercent();
            Double warn = rule.warningThresholdPercent();
            Double info = rule.infoThresholdPercent();
            if (crit != null && percentUsed >= crit) return AlertSeverity.CRITICAL;
            if (warn != null && percentUsed >= warn) return AlertSeverity.WARNING;
            if (info != null && percentUsed >= info) return AlertSeverity.INFO;
        }
        // fallback defaults
        if (percentUsed >= 100.0) return AlertSeverity.CRITICAL;
        if (percentUsed >= 75.0) return AlertSeverity.WARNING;
        if (percentUsed >= 50.0) return AlertSeverity.INFO;
        return null;
    }

    private AlertRule findAlertRuleFor(String policyId, String serviceName, String sliId) {
        try {
            return policyRegistry.findById(policyId).map(policy -> {
                for (var svc : policy.services()) {
                    if (!svc.name().equals(serviceName)) continue;
                    for (SliDefinition sli : svc.slis()) {
                        if (!sli.id().equals(sliId)) continue;
                        var rules = sli.alertRules();
                        if (rules != null && !rules.isEmpty()) return rules.get(0);
                        return null;
                    }
                }
                return null;
            }).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}
