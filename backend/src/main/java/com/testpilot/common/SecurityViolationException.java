package com.testpilot.common;

import org.springframework.http.HttpStatus;

public class SecurityViolationException extends TestPilotException {
    public SecurityViolationException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
