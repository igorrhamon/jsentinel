package io.sentinel.sre.application.alert;

import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.policy.AlertRule;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.DedupKeyField;
import io.sentinel.sre.domain.time.Clock;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public class AlertDecisionService {

    private final AlertDeduplicator deduplicator;
    private final AlertRateLimiter rateLimiter;
    private final Clock clock;
    private final SentinelMetrics sentinelMetrics;
    private final Map<String, AlertDispatcher> dispatcherByChannel;

    @Inject
    public AlertDecisionService(AlertDeduplicator deduplicator,
                                AlertRateLimiter rateLimiter,
                                Clock clock,
                                SentinelMetrics sentinelMetrics,
                                Instance<AlertDispatcher> dispatchers) {
        this.deduplicator = deduplicator;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.sentinelMetrics = sentinelMetrics;
        Map<String, AlertDispatcher> map = new LinkedHashMap<>();
        dispatchers.forEach(dispatcher -> map.put(dispatcher.channelId(), dispatcher));
        this.dispatcherByChannel = Map.copyOf(map);
    }

    public AlertDecisionService(AlertDeduplicator deduplicator,
                                AlertRateLimiter rateLimiter,
                                Clock clock,
                                SentinelMetrics sentinelMetrics,
                                List<AlertDispatcher> dispatchers) {
        this.deduplicator = deduplicator;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
        this.sentinelMetrics = sentinelMetrics;
        Map<String, AlertDispatcher> map = new LinkedHashMap<>();
        dispatchers.forEach(dispatcher -> map.put(dispatcher.channelId(), dispatcher));
        this.dispatcherByChannel = Map.copyOf(map);
    }

    public void evaluateAndDispatch(Policy policy,
                                    MonitoredServiceConfig service,
                                    List<EvaluationResult> serviceResults) {
        for (EvaluationResult result : serviceResults) {
            if (result.status() != EvaluationStatus.DEGRADED) {
                continue;
            }

            Optional<SliDefinition> definition = service.slis().stream()
                    .filter(sli -> sli.id().equals(result.sliId()))
                    .findFirst();
            if (definition.isEmpty() || definition.get().alertRules() == null) {
                continue;
            }

            for (AlertRule alertRule : definition.get().alertRules()) {
                String dedupKey = dedupKeyFor(policy, result, alertRule);
                if (deduplicator.isSuppressed(dedupKey, clock.now())) {
                    sentinelMetrics.incrementAlertSuppressed(policy.id(), alertRule.channel(), alertRule.severity().name().toLowerCase());
                    continue;
                }
                if (!rateLimiter.allow(dedupKey, clock.now(), alertRule.rateLimit())) {
                    sentinelMetrics.incrementAlertSuppressed(policy.id(), alertRule.channel(), alertRule.severity().name().toLowerCase());
                    continue;
                }

                AlertPayload payload = new AlertPayload(
                        policy.id(),
                        policy.version(),
                        service.name(),
                        result.sliId(),
                        alertRule.severity(),
                        result.measuredValue() == null ? Double.NaN : result.measuredValue(),
                        result.targetValue(),
                        result.windowStart(),
                        result.windowEnd(),
                        dedupKey
                );

                dispatch(alertRule.channel(), payload);
                deduplicator.recordDispatch(dedupKey, result.windowStart(), clock.now(), alertRule.suppressionWindowSeconds());
                sentinelMetrics.incrementAlertDispatched(policy.id(), alertRule.channel(), alertRule.severity().name().toLowerCase());
            }
        }
    }

    private void dispatch(String channel, AlertPayload payload) {
        AlertDispatcher dispatcher = dispatcherByChannel.get(channel);
        if (dispatcher != null) {
            dispatcher.dispatch(payload);
            return;
        }
        dispatcherByChannel.values().stream().findFirst().ifPresent(d -> d.dispatch(payload));
    }

    private String dedupKeyFor(Policy policy, EvaluationResult result, AlertRule alertRule) {
        List<String> keyParts = new ArrayList<>();
        for (DedupKeyField field : alertRule.dedupKeyFields()) {
            switch (field) {
                case POLICY_ID -> keyParts.add("policy_id=" + policy.id());
                case POLICY_VERSION -> keyParts.add("policy_version=" + policy.version());
                case EVALUATION_WINDOW_START -> keyParts.add("window_start=" + result.windowStart());
                case SLI_TYPE -> keyParts.add("sli_type=" + result.sliType().name());
                case SEVERITY -> keyParts.add("severity=" + alertRule.severity().name());
            }
        }
        return String.join("|", keyParts);
    }
}
