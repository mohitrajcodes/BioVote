package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleException extends BioVoteException {
    public BusinessRuleException(String message, String errorCode) {
        super(message, HttpStatus.BAD_REQUEST, errorCode);
    }

    public BusinessRuleException(String message, HttpStatus status, String errorCode) {
        super(message, status, errorCode);
    }
}
