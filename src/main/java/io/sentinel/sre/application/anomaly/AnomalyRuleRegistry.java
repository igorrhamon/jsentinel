package io.sentinel.sre.application.anomaly;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@ApplicationScoped
public class AnomalyRuleRegistry {

    private final List<AnomalyDetectionRule> rules = new CopyOnWriteArrayList<>();

    public void register(AnomalyDetectionRule rule) {
        rules.add(rule);
    }

    public void replaceAll(List<AnomalyDetectionRule> newRules) {
        rules.clear();
        rules.addAll(newRules);
    }

    public List<AnomalyDetectionRule> all() {
        return Collections.unmodifiableList(rules);
    }
}
