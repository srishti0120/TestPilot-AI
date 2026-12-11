package com.testpilot.common;

import org.springframework.http.HttpStatus;

public class StorageException extends TestPilotException {
    public StorageException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}
