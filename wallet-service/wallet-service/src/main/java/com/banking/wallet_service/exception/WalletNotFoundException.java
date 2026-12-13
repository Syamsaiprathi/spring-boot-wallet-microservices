package com.banking.wallet_service.exception;

public class WalletNotFoundException extends RuntimeException {
    /**
     * Creates an exception describing a missing wallet.
     *
     * @param message the failure description
     */
    public WalletNotFoundException(String message) {
        super(message);
    }
}
