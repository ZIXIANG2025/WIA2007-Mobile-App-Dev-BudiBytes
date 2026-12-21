package com.um.rainguard.aitriage;

/** Default client until the team selects and configures a provider. */
public final class UnconfiguredAiTriageClient implements AiTriageClient {
    @Override
    public AiTriageResult analyze(TriageInput input) throws AiTriageUnavailableException {
        throw new AiTriageUnavailableException();
    }
}
