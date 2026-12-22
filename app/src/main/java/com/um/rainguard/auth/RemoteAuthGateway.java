package com.um.rainguard.auth;

/** Optional remote identity provider (Firebase Auth REST API). */
public interface RemoteAuthGateway {
    boolean isConfigured();

    RemoteAuthResult signUpWithEmail(String email, String password, String displayName);

    RemoteAuthResult signInWithEmail(String email, String password);

    RemoteAuthResult signInWithGoogleIdToken(String googleIdToken);

    final class RemoteAuthResult {
        public enum Status {
            SUCCESS,
            INVALID_CREDENTIALS,
            EMAIL_EXISTS,
            WEAK_PASSWORD,
            FALLBACK_TO_LOCAL,
            ERROR
        }

        public final Status status;
        public final String displayName;
        public final String message;

        public RemoteAuthResult(Status status, String displayName, String message) {
            this.status = status;
            this.displayName = displayName == null ? "" : displayName;
            this.message = message;
        }

        public static RemoteAuthResult success(String displayName) {
            return new RemoteAuthResult(Status.SUCCESS, displayName, null);
        }

        public static RemoteAuthResult fallback(String message) {
            return new RemoteAuthResult(Status.FALLBACK_TO_LOCAL, null, message);
        }

        public static RemoteAuthResult failure(Status status, String message) {
            return new RemoteAuthResult(status, null, message);
        }
    }
}
