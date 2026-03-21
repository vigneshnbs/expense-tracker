package com.example.expensetracker.exception;

/**
 * Exception thrown when a data integrity constraint is violated
 */
public class DataIntegrityException extends RuntimeException {

    public DataIntegrityException(String message) {
        super(message);
    }
}
