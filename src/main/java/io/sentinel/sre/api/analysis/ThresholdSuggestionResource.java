package io.sentinel.sre.api.analysis;

import io.sentinel.sre.application.analysis.ThresholdSuggestionService;
import jakarta.inject.Inject;
import jakarta.validation.constraints.*;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

import java.time.Duration;

@Path("/api/v1/sli/threshold-suggestions")
@Produces(MediaType.APPLICATION_JSON)
public class ThresholdSuggestionResource {

    @Inject
    ThresholdSuggestionService service;

    @GET
    public ThresholdSuggestionResponse suggest(
            @QueryParam("policyId")      @NotBlank String policyId,
            @QueryParam("serviceName")   @NotBlank String serviceName,
            @QueryParam("sliId")         @NotBlank String sliId,
            @QueryParam("historyWindow") @DefaultValue("7d") String historyWindow,
            @QueryParam("confidenceLevel") @DefaultValue("0.95")
                @DecimalMin("0.01") @DecimalMax("0.9999") double confidenceLevel,
            @QueryParam("bootstrapSamples") @DefaultValue("2000")
                @Min(200) @Max(5000) int bootstrapSamples
    ) {
        Duration window = parseHistoryWindow(historyWindow);
        return ThresholdSuggestionResponse.from(
                service.suggest(policyId, serviceName, sliId, window, confidenceLevel, bootstrapSamples));
    }

    private Duration parseHistoryWindow(String raw) {
        if (raw == null || raw.isBlank()) return Duration.ofDays(7);
        // shorthand: 1d, 7d, 30d, 1h, etc.
        if (raw.endsWith("d")) {
            try {
                return Duration.ofDays(Long.parseLong(raw.substring(0, raw.length() - 1)));
            } catch (NumberFormatException ignored) {}
        }
        if (raw.endsWith("h")) {
            try {
                return Duration.ofHours(Long.parseLong(raw.substring(0, raw.length() - 1)));
            } catch (NumberFormatException ignored) {}
        }
        try {
            return Duration.parse(raw); // ISO-8601
        } catch (Exception e) {
            throw new BadRequestException("Invalid historyWindow format: " + raw
                    + ". Use shorthand (7d, 24h) or ISO-8601 (PT168H).");
        }
    }
}
