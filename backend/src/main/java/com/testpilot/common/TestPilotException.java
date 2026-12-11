package com.testpilot.common;

import org.springframework.http.HttpStatus;

public abstract class TestPilotException extends RuntimeException {

    private final HttpStatus status;

    protected TestPilotException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    protected TestPilotException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
