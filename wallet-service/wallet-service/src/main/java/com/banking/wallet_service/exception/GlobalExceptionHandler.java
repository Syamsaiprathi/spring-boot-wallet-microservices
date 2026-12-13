package com.banking.wallet_service.exception;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Converts a missing wallet exception into a not-found response.
     *
     * @param ex the exception describing the missing wallet
     * @return a not-found problem detail
     */
    @ExceptionHandler(WalletNotFoundException.class)
    public ProblemDetail handleNotFound(WalletNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Converts an optimistic locking failure into a conflict response.
     *
     * @param ex the concurrency exception
     * @return a conflict problem detail
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
     public ProblemDetail handleConcurrencyConflict(
         OptimisticLockingFailureException ex
     ) {
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT,
            "Wallet was updated concurrently. Please retry the transaction."
        );
    }

    /**
     * Converts an invalid request argument into a bad-request response.
     *
     * @param ex the exception describing the invalid argument
     * @return a bad-request problem detail
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleBadRequest(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * Converts request validation failures into a bad-request response.
     *
     * @param ex the validation exception
     * @return a bad-request problem detail
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .findFirst()
            .orElse("Validation failed");
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Converts an insufficient-funds exception into an unprocessable response.
     *
     * @param ex the exception describing the failed transaction
     * @return an unprocessable problem detail
     */
    @ExceptionHandler(InsufficientFundsException.class)
    public ProblemDetail handleInsufficientFunds(InsufficientFundsException ex) {
        String message = ex.getMessage() != null
            ? ex.getMessage()
            : "Insufficient funds for this transaction";
        return ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_ENTITY,
            message
        );
    }
}
