package io.sentinel.sre.application.alert;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class ErrorBudgetHistoryStore {

    public static record Sample(Instant timestamp, Double percentUsed) {}

    private static final int DEFAULT_MAX_SAMPLES = 240;

    private int maxSamples = DEFAULT_MAX_SAMPLES;

    private static final String JDBC_URL = "jdbc:sqlite:./data/sentinel.db";

    @PostConstruct
    void init() {
        try {
            java.nio.file.Path parent = java.nio.file.Paths.get("./data");
            java.nio.file.Files.createDirectories(parent);
            try (Connection c = java.sql.DriverManager.getConnection(JDBC_URL)) {
                try (PreparedStatement ddl = c.prepareStatement(
                        "CREATE TABLE IF NOT EXISTS error_budget_history (" +
                                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                                "policy_id TEXT, service_name TEXT, sli_id TEXT, timestamp_millis INTEGER, percent_used REAL)")) {
                    ddl.execute();
                }
                try (PreparedStatement idx = c.prepareStatement(
                        "CREATE INDEX IF NOT EXISTS idx_ebh_key_ts ON error_budget_history(policy_id, service_name, sli_id, timestamp_millis)")) {
                    idx.execute();
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize error_budget_history table", e);
        }
    }

    public void addSample(String policyId, String serviceName, String sliId, Instant timestamp, Double percentUsed) {
        long ts = timestamp == null ? Instant.now().toEpochMilli() : timestamp.toEpochMilli();
        Double value = percentUsed == null ? Double.NaN : percentUsed;
        try (Connection c = java.sql.DriverManager.getConnection(JDBC_URL)) {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO error_budget_history(policy_id, service_name, sli_id, timestamp_millis, percent_used) VALUES(?,?,?,?,?)")) {
                ps.setString(1, policyId);
                ps.setString(2, serviceName);
                ps.setString(3, sliId);
                ps.setLong(4, ts);
                if (value.isNaN()) ps.setNull(5, java.sql.Types.REAL); else ps.setDouble(5, value);
                ps.executeUpdate();
            }

            try (PreparedStatement prune = c.prepareStatement(
                    "DELETE FROM error_budget_history WHERE id IN (" +
                            "SELECT id FROM error_budget_history WHERE policy_id=? AND service_name=? AND sli_id=? ORDER BY timestamp_millis DESC LIMIT -1 OFFSET ?)") ) {
                prune.setString(1, policyId);
                prune.setString(2, serviceName);
                prune.setString(3, sliId);
                prune.setInt(4, maxSamples);
                prune.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to insert/prune error budget sample", e);
        }
    }

    public List<Sample> getSamples(String policyId, String serviceName, String sliId, int maxResults) {
        List<Sample> out = new ArrayList<>();
        String sqlBase = "SELECT timestamp_millis, percent_used FROM error_budget_history WHERE policy_id=? AND service_name=? AND sli_id=?";
        String sql;
        if (maxResults > 0) {
            sql = "SELECT timestamp_millis, percent_used FROM (SELECT * FROM error_budget_history WHERE policy_id=? AND service_name=? AND sli_id=? ORDER BY timestamp_millis DESC LIMIT ?) ORDER BY timestamp_millis ASC";
        } else {
            sql = sqlBase + " ORDER BY timestamp_millis ASC";
        }
        try (Connection c = java.sql.DriverManager.getConnection(JDBC_URL)) {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, policyId);
                ps.setString(2, serviceName);
                ps.setString(3, sliId);
                if (maxResults > 0) ps.setInt(4, maxResults);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        long ts = rs.getLong(1);
                        double v = rs.getDouble(2);
                        if (rs.wasNull()) out.add(new Sample(Instant.ofEpochMilli(ts), Double.NaN));
                        else out.add(new Sample(Instant.ofEpochMilli(ts), v));
                    }
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to query error budget history", e);
        }
        return out;
    }
}
