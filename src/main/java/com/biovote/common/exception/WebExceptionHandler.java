package com.biovote.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ControllerAdvice(annotations = Controller.class)
public class WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(WebExceptionHandler.class);

    @ExceptionHandler(BioVoteException.class)
    public String handleBioVoteException(BioVoteException ex, HttpServletRequest request,
                                         HttpServletResponse response, Model model) {
        response.setStatus(ex.getStatus().value());
        model.addAttribute("statusCode", ex.getStatus().value());
        model.addAttribute("errorTitle", ex.getErrorCode());
        model.addAttribute("errorMessage", ex.getMessage());
        model.addAttribute("path", request.getRequestURI());
        return "error/error";
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDenied(HttpServletRequest request, HttpServletResponse response, Model model) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        model.addAttribute("statusCode", HttpStatus.FORBIDDEN.value());
        model.addAttribute("errorTitle", "Access Denied");
        model.addAttribute("errorMessage", "You do not have permission to view this page.");
        model.addAttribute("path", request.getRequestURI());
        return "error/error";
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public String handleNotFound(HttpServletRequest request, HttpServletResponse response, Model model) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute("statusCode", HttpStatus.NOT_FOUND.value());
        model.addAttribute("errorTitle", "Page Not Found");
        model.addAttribute("errorMessage", "The requested page or resource could not be found.");
        model.addAttribute("path", request.getRequestURI());
        return "error/error";
    }

    @ExceptionHandler(DataAccessException.class)
    public String handleDataAccess(DataAccessException ex, HttpServletRequest request,
                                   HttpServletResponse response, Model model) {
        log.error("Web database error on {}", request.getRequestURI(), ex);
        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        model.addAttribute("statusCode", HttpStatus.SERVICE_UNAVAILABLE.value());
        model.addAttribute("errorTitle", "Service Unavailable");
        model.addAttribute("errorMessage", "The database is temporarily unavailable. Please try again shortly.");
        model.addAttribute("path", request.getRequestURI());
        return "error/error";
    }

    @ExceptionHandler(Exception.class)
    public String handleGeneric(Exception ex, HttpServletRequest request,
                                HttpServletResponse response, Model model) {
        log.error("Unexpected web error on {}", request.getRequestURI(), ex);
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("statusCode", HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("errorTitle", "Unexpected Error");
        model.addAttribute("errorMessage", "Something went wrong while processing your request.");
        model.addAttribute("path", request.getRequestURI());
        return "error/error";
    }
}
