package com.marlowefinch.ops;

import java.util.List;

/** Thrown when request parameters fail validation. Mapped to 400 by {@link ApiExceptionHandler}. */
class InvalidRequestException extends RuntimeException {

    private final List<String> errors;

    InvalidRequestException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = errors;
    }

    List<String> errors() {
        return errors;
    }
}
