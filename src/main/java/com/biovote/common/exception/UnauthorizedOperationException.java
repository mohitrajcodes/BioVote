package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedOperationException extends BioVoteException {
    public UnauthorizedOperationException(String message) {
        super(message, HttpStatus.FORBIDDEN, "FORBIDDEN_OPERATION");
    }
}
