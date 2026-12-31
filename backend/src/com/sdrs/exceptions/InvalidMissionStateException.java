package com.sdrs.exceptions;

public class InvalidMissionStateException extends RuntimeException {
    public InvalidMissionStateException(String message) {
        super(message);
    }
}
