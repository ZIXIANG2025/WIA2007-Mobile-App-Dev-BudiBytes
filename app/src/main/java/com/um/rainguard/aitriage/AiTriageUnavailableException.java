package com.um.rainguard.aitriage;

/** Signals that no remote provider is configured yet. */
public final class AiTriageUnavailableException extends Exception {
    public AiTriageUnavailableException() {
        super();
    }

    public AiTriageUnavailableException(String message) {
        super(message);
    }
}
