package com.bananabill.common.security;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validator implementation for @Sanitized annotation.
 * Uses InputSanitizer to clean the input string.
 */
public class SanitizeValidator implements ConstraintValidator<Sanitized, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }

        // We don't just return true/false; we want to check if it contains XSS
        // but since we are using Bean Validation, we usually fail if it's "dirty"
        // or actually replace it?
        // Note: Bean Validators cannot easily mutate the value.
        // To mutate, we'd need a Jackson Deserializer.
        // For a validator, we enforce "Cleanliness".

        return !InputSanitizer.containsXss(value);
    }
}
