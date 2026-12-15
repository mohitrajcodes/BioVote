package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class BiometricException extends BioVoteException {
    public BiometricException(String message, HttpStatus status, String errorCode) {
        super(message, status, errorCode);
    }
}
