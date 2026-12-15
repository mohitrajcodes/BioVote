package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class DuplicateResourceException extends BioVoteException {
    public DuplicateResourceException(String message, String errorCode) {
        super(message, HttpStatus.CONFLICT, errorCode);
    }
}
