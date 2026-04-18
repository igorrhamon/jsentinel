package io.sentinel.sre.application.engine;

import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;

@ApplicationScoped
public class TraceabilityHashService {

    public String hash(String policyId, String policyVersion, Instant referenceTimestamp, String metricSnapshotHash) {
        String value = String.join("|",
                sanitize(policyId),
                sanitize(policyVersion),
                String.valueOf(referenceTimestamp),
                sanitize(metricSnapshotHash));
        return "sha256:" + sha256Hex(value);
    }

    private String sanitize(String value) {
        return value == null ? "" : value;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    builder.append('0');
                }
                builder.append(hex);
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
