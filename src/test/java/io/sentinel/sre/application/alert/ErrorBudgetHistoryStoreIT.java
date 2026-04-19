package io.sentinel.sre.application.alert;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ErrorBudgetHistoryStoreIT {

    private ErrorBudgetHistoryStore store;

    @BeforeEach
    void setup() {
        store = new ErrorBudgetHistoryStore();
        store.init();
    }

    @Test
    void insertAndPruneKeepsMaxSamples() {
        String policyId = "it-policy-" + System.nanoTime();
        String service = "it-service-" + System.nanoTime();
        String sli = "it-sli-" + System.nanoTime();

        int totalToInsert = 260; // more than DEFAULT_MAX_SAMPLES (240)
        for (int i = 0; i < totalToInsert; i++) {
            Instant ts = Instant.ofEpochMilli(System.currentTimeMillis() + i);
            store.addSample(policyId, service, sli, ts, (double) i);
        }

        List<ErrorBudgetHistoryStore.Sample> samples = store.getSamples(policyId, service, sli, 0);
        assertEquals(240, samples.size(), "Prune should keep DEFAULT_MAX_SAMPLES samples");

        ErrorBudgetHistoryStore.Sample last = samples.get(samples.size() - 1);
        assertEquals((double) (totalToInsert - 1), last.percentUsed());
    }
}
