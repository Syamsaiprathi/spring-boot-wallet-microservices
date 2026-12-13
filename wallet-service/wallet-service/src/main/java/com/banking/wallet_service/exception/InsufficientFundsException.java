package com.banking.wallet_service.exception;

public class InsufficientFundsException extends RuntimeException {
    /**
     * Creates an exception describing an insufficient-funds failure.
     *
     * @param message the failure description
     */
    public InsufficientFundsException(String message) {
        super(message);
    }
}
