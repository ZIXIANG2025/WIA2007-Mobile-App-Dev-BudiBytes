package com.um.rainguard.data.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class Result<T> {

    private final boolean success;
    @Nullable
    private final T data;
    @Nullable
    private final String errorMessage;

    private Result(boolean success, @Nullable T data, @Nullable String errorMessage) {
        this.success = success;
        this.data = data;
        this.errorMessage = errorMessage;
    }

    public static <T> Result<T> success(@Nullable T data) {
        return new Result<>(true, data, null);
    }

    public static <T> Result<T> failure(@NonNull String errorMessage) {
        return new Result<>(false, null, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    @Nullable
    public T getData() {
        return data;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }
}
