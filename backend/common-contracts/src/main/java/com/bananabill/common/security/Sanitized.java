package com.bananabill.common.security;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

/**
 * Custom annotation to sanitize string inputs using InputSanitizer.
 * Can be applied to fields or parameters to strip HTML and script tags.
 */
@Documented
@Constraint(validatedBy = SanitizeValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
public @interface Sanitized {
    String message() default "Invalid input: Potential XSS or HTML detected";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
