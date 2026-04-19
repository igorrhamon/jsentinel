package io.sentinel.sre.infrastructure.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.sentinel.sre.domain.policy.AggregationConfig;
import io.sentinel.sre.domain.policy.AlertRule;
import io.sentinel.sre.domain.policy.LabelSchema;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.QuantileConfig;
import io.sentinel.sre.domain.policy.RateLimit;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.CardinalityExceededAction;
import io.sentinel.sre.domain.policy.enums.ComparisonOperator;
import io.sentinel.sre.domain.policy.enums.DedupKeyField;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.QuantileMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@ApplicationScoped
public class PolicyYamlParser {

    private final ObjectMapper objectMapper = new ObjectMapper(new YAMLFactory());

    public Policy parseFile(Path path) {
        try {
            String content = Files.readString(path);
            Policy policy = parseContent(content);
            String hash = sha256(content);
            return new Policy(policy.id(), policy.version(), policy.schemaVersion(), policy.createdAt(), policy.services(), hash);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to parse YAML file " + path, e);
        }
    }

    public Policy parseContent(String yaml) {
        try {
            JsonNode root = objectMapper.readTree(yaml);
            JsonNode metadata = node(root, "metadata");

            String id = text(metadata, "id", text(root, "id", null));
            String version = text(metadata, "version", text(root, "version", "1.0.0"));
            String createdAtRaw = text(metadata, "createdAt", text(root, "createdAt", Instant.now().toString()));
            int schemaVersion = intValue(root, "schemaVersion", 1);

            List<MonitoredServiceConfig> services = new ArrayList<>();
            JsonNode servicesNode = node(root, "services");
            if (servicesNode != null && servicesNode.isArray()) {
                for (JsonNode serviceNode : servicesNode) {
                    services.add(parseService(serviceNode));
                }
            }

            return new Policy(
                    id,
                    version,
                    schemaVersion,
                    Instant.parse(createdAtRaw),
                    List.copyOf(services),
                    null
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse policy YAML content", e);
        }
    }

    private MonitoredServiceConfig parseService(JsonNode serviceNode) {
        String name = text(serviceNode, "name", null);
        JsonNode aggregationNode = node(serviceNode, "aggregation");
        AggregationStrategy aggregationStrategy = enumValue(
                text(aggregationNode, "strategy", "worst-case"),
                AggregationStrategy.class,
                AggregationStrategy.WORST_CASE
        );

        AggregationConfig aggregationConfig = new AggregationConfig(
                parseWeights(node(aggregationNode, "weights")),
                doubleOrNull(aggregationNode, "quorumFraction"),
                intOrNull(aggregationNode, "quorumCount")
        );

        List<SliDefinition> slis = new ArrayList<>();
        JsonNode slisNode = node(serviceNode, "slis");
        if (slisNode != null && slisNode.isArray()) {
            for (JsonNode sliNode : slisNode) {
                slis.add(parseSli(sliNode));
            }
        }

        return new MonitoredServiceConfig(name, List.copyOf(slis), aggregationStrategy, aggregationConfig, null);
    }

    private SliDefinition parseSli(JsonNode sliNode) {
        SliType sliType = enumValue(text(sliNode, "type", null), SliType.class, SliType.AVAILABILITY);
        EvaluationMethod method = enumValue(
                text(sliNode, "evaluationMethod", "ratio"),
                EvaluationMethod.class,
                EvaluationMethod.RATIO
        );

        MetricSourceRef metricSource = parseMetricSource(node(sliNode, "metricSource"));
        SloTarget sloTarget = parseSlo(node(sliNode, "slo"));

        List<AlertRule> alertRules = new ArrayList<>();
        JsonNode alertNode = node(sliNode, "alertRules");
        if (alertNode != null && alertNode.isArray()) {
            for (JsonNode ruleNode : alertNode) {
                alertRules.add(parseAlertRule(ruleNode));
            }
        }

        JsonNode quantileNode = node(sliNode, "quantileConfig");
        QuantileConfig quantileConfig = null;
        if (quantileNode != null) {
            quantileConfig = new QuantileConfig(
                    bool(quantileNode, "quantilesPrecomputed", false),
                    intOrNull(quantileNode, "percentile"),
                    enumValue(text(quantileNode, "quantileMethod", "summary"), QuantileMethod.class, QuantileMethod.SUMMARY),
                    doubleOrNull(quantileNode, "errorMargin")
            );
        }

        return new SliDefinition(
                text(sliNode, "id", null),
                sliType,
                method,
                metricSource,
                sloTarget,
                List.copyOf(alertRules),
                longValue(sliNode, "stalenessThresholdSeconds", 120),
                doubleOrNull(sliNode, "minCoverage"),
                quantileConfig
        );
    }

    private MetricSourceRef parseMetricSource(JsonNode metricNode) {
        return new MetricSourceRef(
                text(metricNode, "sourceId", null),
                text(metricNode, "query", null),
                enumValue(text(metricNode, "expectedUnit", "ratio"), MetricUnit.class, MetricUnit.RATIO),
                longValue(metricNode, "expectedResolutionSeconds", 60),
                parseLabelSchema(node(metricNode, "labelSchema"))
        );
    }

    private LabelSchema parseLabelSchema(JsonNode labelSchemaNode) {
        if (labelSchemaNode == null || labelSchemaNode.isNull()) {
            return null;
        }
        List<String> allowedKeys = new ArrayList<>();
        JsonNode keysNode = node(labelSchemaNode, "allowedKeys");
        if (keysNode != null && keysNode.isArray()) {
            keysNode.forEach(node -> allowedKeys.add(node.asText()));
        }

        return new LabelSchema(
                List.copyOf(allowedKeys),
                intOrNull(labelSchemaNode, "maxCardinality"),
                enumValue(text(labelSchemaNode, "cardinalityExceededAction", "annotate"), CardinalityExceededAction.class, CardinalityExceededAction.ANNOTATE)
        );
    }

    private SloTarget parseSlo(JsonNode sloNode) {
        JsonNode windowNode = node(sloNode, "window");
        WindowSpec window = new WindowSpec(
                enumValue(text(windowNode, "type", "rolling"), WindowType.class, WindowType.ROLLING),
                parseDurationSeconds(text(windowNode, "size", "30m")),
                enumValue(text(windowNode, "alignment", "policy_aligned"), WindowAlignment.class, WindowAlignment.POLICY_ALIGNED),
                parseDurationSeconds(text(windowNode, "maxAllowedLateness", "2m")),
                doubleOrNull(windowNode, "minCoverage")
        );

        return new SloTarget(
                doubleValue(sloNode, "targetValue", 0.0),
                intOrNull(sloNode, "percentile"),
                enumValue(text(sloNode, "comparison", "greater_than_or_equal"), ComparisonOperator.class, ComparisonOperator.GREATER_THAN_OR_EQUAL),
                enumValue(text(sloNode, "severity", "critical"), AlertSeverity.class, AlertSeverity.CRITICAL),
                window
        );
    }

    private AlertRule parseAlertRule(JsonNode ruleNode) {
        List<DedupKeyField> dedupFields = new ArrayList<>();
        JsonNode dedupFieldsNode = node(ruleNode, "dedupKeyFields");
        if (dedupFieldsNode != null && dedupFieldsNode.isArray()) {
            dedupFieldsNode.forEach(field -> dedupFields.add(enumValue(field.asText(), DedupKeyField.class, DedupKeyField.POLICY_ID)));
        }
        RateLimit rateLimit = null;
        JsonNode rateNode = node(ruleNode, "rateLimit");
        if (rateNode != null) {
            rateLimit = new RateLimit(
                    intValue(rateNode, "maxDispatches", 1),
                    longValue(rateNode, "perWindowSeconds", 60)
            );
        }

        // optional error-budget thresholds (percent used)
        JsonNode thresholdsNode = node(ruleNode, "errorBudgetThresholds");
        Double infoThreshold = null;
        Double warningThreshold = null;
        Double criticalThreshold = null;
        if (thresholdsNode != null) {
            infoThreshold = doubleOrNull(thresholdsNode, "info");
            warningThreshold = doubleOrNull(thresholdsNode, "warning");
            criticalThreshold = doubleOrNull(thresholdsNode, "critical");
        }

        return new AlertRule(
            text(ruleNode, "channel", null),
            enumValue(text(ruleNode, "severity", "critical"), AlertSeverity.class, AlertSeverity.CRITICAL),
            List.copyOf(dedupFields),
            longValue(ruleNode, "suppressionWindowSeconds", 1800),
            rateLimit,
            infoThreshold,
            warningThreshold,
            criticalThreshold
        );
    }

    private long parseDurationSeconds(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        if (trimmed.endsWith("ms")) {
            return Math.max(1L, Math.round(Double.parseDouble(trimmed.substring(0, trimmed.length() - 2)) / 1000.0));
        }
        if (trimmed.endsWith("s")) {
            return Long.parseLong(trimmed.substring(0, trimmed.length() - 1));
        }
        if (trimmed.endsWith("m")) {
            return Long.parseLong(trimmed.substring(0, trimmed.length() - 1)) * 60;
        }
        if (trimmed.endsWith("h")) {
            return Long.parseLong(trimmed.substring(0, trimmed.length() - 1)) * 3600;
        }
        if (trimmed.endsWith("d")) {
            return Long.parseLong(trimmed.substring(0, trimmed.length() - 1)) * 86400;
        }
        return Long.parseLong(trimmed);
    }

    private Map<String, Double> parseWeights(JsonNode weightsNode) {
        if (weightsNode == null || !weightsNode.isObject()) {
            return null;
        }
        java.util.LinkedHashMap<String, Double> map = new java.util.LinkedHashMap<>();
        weightsNode.fields().forEachRemaining(entry -> map.put(entry.getKey(), entry.getValue().asDouble()));
        return Map.copyOf(map);
    }

    private JsonNode node(JsonNode root, String name) {
        if (root == null || root.isNull()) {
            return null;
        }
        JsonNode node = root.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        return node;
    }

    private String text(JsonNode node, String name, String defaultValue) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? defaultValue : valueNode.asText(defaultValue);
    }

    private int intValue(JsonNode node, String name, int defaultValue) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? defaultValue : valueNode.asInt(defaultValue);
    }

    private Integer intOrNull(JsonNode node, String name) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? null : valueNode.asInt();
    }

    private long longValue(JsonNode node, String name, long defaultValue) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? defaultValue : valueNode.asLong(defaultValue);
    }

    private boolean bool(JsonNode node, String name, boolean defaultValue) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? defaultValue : valueNode.asBoolean(defaultValue);
    }

    private double doubleValue(JsonNode node, String name, double defaultValue) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? defaultValue : valueNode.asDouble(defaultValue);
    }

    private Double doubleOrNull(JsonNode node, String name) {
        JsonNode valueNode = node(node, name);
        return valueNode == null ? null : valueNode.asDouble();
    }

    private <T extends Enum<T>> T enumValue(String rawValue, Class<T> enumClass, T defaultValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return defaultValue;
        }
        String normalized = rawValue
                .trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_');
        try {
            return Enum.valueOf(enumClass, normalized);
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    builder.append('0');
                }
                builder.append(hex);
            }
            return "sha256:" + builder;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute policy hash", e);
        }
    }
}
