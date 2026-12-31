package com.java.planta_criteria.utils;

import org.hibernate.exception.ConstraintViolationException;

public final class DatabaseConstraintUtils {

    private DatabaseConstraintUtils() {
    }

    public static boolean matches(
        Throwable exception,
        String constraintName
    ) {

        Throwable cause = exception;

        while (cause != null) {

            if (
                cause instanceof ConstraintViolationException violation
                && constraintName.equals(
                    violation.getConstraintName()
                )
            ) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }
}
