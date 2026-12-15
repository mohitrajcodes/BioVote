package com.biovote.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BioVoteException {
    public ResourceNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    }
}
