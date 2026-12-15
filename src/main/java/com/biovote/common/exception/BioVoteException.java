package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class BioVoteException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public BioVoteException(String message, HttpStatus status, String errorCode) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
