package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyEvidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.micrometer.core.instrument.Timer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class AnomalyDetectionAgent {

    private static final Logger LOG = Logger.getLogger(AnomalyDetectionAgent.class);

    private final AnomalyRuleRegistry ruleRegistry;
    private final BaselineCalculator baselineCalculator;
    private final SpikeDetector spikeDetector;
    private final DeviationDetector deviationDetector;
    private final TrendDetector trendDetector;
    private final AnomalyClassifier classifier;
    private final AnomalyEvidenceFactory evidenceFactory;
    private final SentinelMetrics sentinelMetrics;
    private final io.sentinel.sre.application.executor.MetricsProvider metricsProvider;

    @Inject
    public AnomalyDetectionAgent(AnomalyRuleRegistry ruleRegistry,
                                  BaselineCalculator baselineCalculator,
                                  SpikeDetector spikeDetector,
                                  DeviationDetector deviationDetector,
                                  TrendDetector trendDetector,
                                  AnomalyEvidenceFactory evidenceFactory,
                                  SentinelMetrics sentinelMetrics,
                                  io.sentinel.sre.application.executor.MetricsProvider metricsProvider) {
        this.ruleRegistry = ruleRegistry;
        this.baselineCalculator = baselineCalculator;
        this.spikeDetector = spikeDetector;
        this.deviationDetector = deviationDetector;
        this.trendDetector = trendDetector;
        this.classifier = new AnomalyClassifier();
        this.evidenceFactory = evidenceFactory;
        this.sentinelMetrics = sentinelMetrics;
        this.metricsProvider = metricsProvider;
    }

    public List<AnomalyEvidence> detectAll(Instant evaluationTimestamp) {
        List<AnomalyDetectionRule> rules = ruleRegistry.all();
        List<AnomalyEvidence> results = new ArrayList<>();

        for (AnomalyDetectionRule rule : rules) {
            Timer.Sample sample = sentinelMetrics.startAnomalySample();
            try {
                AnomalyEvidence evidence = detectForRule(rule, evaluationTimestamp);
                sentinelMetrics.stopAnomalySample(sample, rule.ruleId());

                if (evidence.anomalyType() != AnomalyType.NO_ANOMALY) {
                    sentinelMetrics.recordAnomaly(evidence);
                    LOG.infof("anomaly_detected rule_id=%s metric_name=%s anomaly_type=%s severity=%s confidence=%s deviation_pct=%s hash=%s",
                            evidence.detectionRuleId(), evidence.metricName(),
                            evidence.anomalyType(), evidence.severity(),
                            evidence.confidence(), evidence.deviationPercent(),
                            evidence.traceabilityHash());
                }
                results.add(evidence);
            } catch (Exception e) {
                sentinelMetrics.stopAnomalySample(sample, rule.ruleId());
                LOG.errorf(e, "Anomaly detection failed for rule %s", rule.ruleId());
            }
        }
        return results;
    }

    private AnomalyEvidence detectForRule(AnomalyDetectionRule rule, Instant evaluationTimestamp) {
        Instant detectionEnd = evaluationTimestamp;
        Instant detectionStart = detectionEnd.minus(rule.detectionWindow());

        BaselineStats baseline = baselineCalculator.computeOrGet(rule, evaluationTimestamp);

        MetricSourceRef ref = new MetricSourceRef(
                rule.metricSourceId(), rule.metricQuery(), MetricUnit.RATIO,
                (long) Math.max(1, rule.scrapeIntervalSeconds()), null);
        MetricSnapshot detectionSnapshot = metricsProvider.fetch(ref, detectionStart, detectionEnd);
        double[] detectionSamples = detectionSnapshot.points().stream()
                .mapToDouble(MetricPoint::value).toArray();

        List<DetectionResult> detectorResults = new ArrayList<>();
        DetectionResult primaryResult = new DetectionResult(
                AnomalyType.NO_ANOMALY, null, null, null,
                io.sentinel.sre.domain.anomaly.AnomalyConfidence.INCONCLUSIVE);

        if (rule.spikeThreshold() != null) {
            DetectionResult r = spikeDetector.detect(detectionSamples, baseline, rule);
            detectorResults.add(r);
            if (r.anomalyType() == AnomalyType.SPIKE) primaryResult = r;
        }
        if (rule.deviationThresholdPercent() != null) {
            DetectionResult r = deviationDetector.detect(detectionSamples, baseline, rule);
            detectorResults.add(r);
            if (r.anomalyType() == AnomalyType.SUSTAINED_DEVIATION
                    && primaryResult.anomalyType() == AnomalyType.NO_ANOMALY) primaryResult = r;
        }
        if (rule.trendSlopeThreshold() != null) {
            DetectionResult r = trendDetector.detect(detectionSamples, baseline, rule);
            detectorResults.add(r);
            if (r.anomalyType() == AnomalyType.TREND_CHANGE
                    && primaryResult.anomalyType() == AnomalyType.NO_ANOMALY) primaryResult = r;
        }

        if (detectorResults.isEmpty()) {
            detectorResults.add(primaryResult);
        }

        AnomalyClassifier.Classification classification = classifier.classify(detectorResults, rule);
        return evidenceFactory.buildFromResult(rule, classification, primaryResult,
                baseline, detectionStart, detectionEnd, evaluationTimestamp);
    }
}
