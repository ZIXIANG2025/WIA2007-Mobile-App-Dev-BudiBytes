package com.um.rainguard.aitriage;

/**
 * Swappable provider boundary. Implementations must not log request/response content or attach
 * reporter identity, and must handle optional photo metadata as untrusted input.
 */
public interface AiTriageClient {
    AiTriageResult analyze(TriageInput input) throws Exception;
}
