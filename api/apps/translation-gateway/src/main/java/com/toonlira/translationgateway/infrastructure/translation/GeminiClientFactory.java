package com.toonlira.translationgateway.infrastructure.translation;

import com.toonlira.translationgateway.application.port.GcpBudget;
import java.time.Duration;

/** Seam for tests: the real factory builds a Vertex AI client under the worker's Application Default Credentials. */
public class GeminiClientFactory {
    private final GcpBudget budget;

    GeminiClientFactory(GcpBudget budget) {
        this.budget = budget;
    }

    GeminiClient create(String projectId, String location, String model, Duration timeout) {
        return new VertexGeminiClient(projectId, location, model, timeout, budget);
    }
}
