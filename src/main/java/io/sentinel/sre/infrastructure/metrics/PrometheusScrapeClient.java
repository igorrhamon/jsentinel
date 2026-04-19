package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import jakarta.enterprise.context.ApplicationScoped;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import org.jboss.logging.Logger;
import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;

@ApplicationScoped
public class PrometheusScrapeClient implements MetricsProvider {

    private static final Logger LOG = Logger.getLogger(PrometheusScrapeClient.class);

    private static final boolean IS_DEV = determineIsDev();

    private static boolean determineIsDev() {
        try {
            Config cfg = ConfigProvider.getConfig();
            return cfg.getOptionalValue("quarkus.profile", String.class).map("dev"::equals).orElse(false);
        } catch (Throwable ignored) {
            return "dev".equals(System.getProperty("quarkus.profile"));
        }
    }

    @Inject
    SentinelMetrics sentinelMetrics;

    @Override
    public MetricSnapshot fetch(MetricSourceRef source, Instant windowStart, Instant windowEnd) {
        try {
            String promBase = System.getenv().getOrDefault("PROMETHEUS_URL", "http://localhost:9090");
            long step = Math.max(1, source.expectedResolutionSeconds());
            String query = URLEncoder.encode(source.query(), StandardCharsets.UTF_8);
            String url = String.format("%s/api/v1/query_range?query=%s&start=%s&end=%s&step=%ss",
                    promBase,
                    query,
                    windowStart.getEpochSecond(),
                    windowEnd.getEpochSecond(),
                    step);

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();

            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (IS_DEV) {
                LOG.infov("Prometheus query url={0}", url);
            }
            ObjectMapper om = new ObjectMapper();
            JsonNode root = om.readTree(resp.body());
            JsonNode data = root.path("data").path("result");

            List<MetricPoint> points = new ArrayList<>();
            if (data.isArray() && data.size() > 0) {
                JsonNode first = data.get(0);
                JsonNode metric = first.path("metric");
                Map<String, String> labels = om.convertValue(metric, Map.class);
                JsonNode values = first.path("values");
                if (values.isArray()) {
                    for (JsonNode v : values) {
                        double val = Double.NaN;
                        if (v.isArray() && v.size() >= 2) {
                            long tsSec = v.get(0).asLong();
                            String sval = v.get(1).asText();
                            try {
                                val = Double.parseDouble(sval);
                            } catch (NumberFormatException e) {
                                val = Double.NaN;
                            }
                            points.add(new MetricPoint(Instant.ofEpochSecond(tsSec), val, labels));
                        }
                    }
                }
            }

                if (IS_DEV) {
                    LOG.infov("Prometheus returned {0} points for source {1}", points.size(), source.sourceId());
                }
                if (points != null && !points.isEmpty() && sentinelMetrics != null) {
                    if (IS_DEV) {
                        LOG.infov("Incrementing snapshot counter for source {0}", source.sourceId());
                    }
                    sentinelMetrics.incrementMetricSnapshotCount(source.sourceId());
                }

                return new MetricSnapshot(
                    source.sourceId(),
                    windowStart,
                    windowEnd,
                    points,
                    List.of(),
                    null,
                    null,
                    "prom-snapshot"
                );
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            return new MetricSnapshot(
                    source.sourceId(),
                    windowStart,
                    windowEnd,
                    List.of(),
                    List.of(),
                    null,
                    null,
                    "error"
            );
        }
    }
}
