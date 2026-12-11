package com.testpilot.common;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends TestPilotException {
    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
