package io.sentinel.sre.domain.evaluation;

import java.util.List;

public record NormalizationRecord(
        boolean performed,
        List<NormalizationDetail> details
) {
}
