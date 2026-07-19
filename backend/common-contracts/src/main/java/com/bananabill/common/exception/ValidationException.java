package com.bananabill.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ValidationException extends BusinessException {

    private final String field;

    public ValidationException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
        this.field = null;
    }

    public ValidationException(String field, String message) {
        super(message, HttpStatus.BAD_REQUEST);
        this.field = field;
    }
}
