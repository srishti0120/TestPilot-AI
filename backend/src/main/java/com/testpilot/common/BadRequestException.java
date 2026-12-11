package com.testpilot.common;

import org.springframework.http.HttpStatus;

public class BadRequestException extends TestPilotException {
    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
