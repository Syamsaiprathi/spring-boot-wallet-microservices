package com.banking.transaction_service.controller;

import com.banking.transaction_service.dto.TransactionResponse;
import com.banking.transaction_service.dto.TransferRequest;
import com.banking.transaction_service.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request
    ) {
        TransactionResponse response = transactionService.transfer(idempotencyKey, request);
        return ResponseEntity.ok(response);
    }

//    @GetMapping
//public ResponseEntity<List<TransactionResponse>> getAllTransactions() {
//    return ResponseEntity.ok(transactionService.getAllTransactions());
//}

    @GetMapping("/wallet/{walletId}")
    public ResponseEntity<List<TransactionResponse>> getWalletTransactions(
            @PathVariable UUID walletId
    ) {
        return ResponseEntity.ok(transactionService.getWalletTransactions(walletId));
    }

    /**
     * Returns paginated transactions with optional wallet, status, date, and key filters.
     */
    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> getTransactions(
        @RequestParam(required = false) UUID walletId,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) Instant fromDate,
        @RequestParam(required = false) Instant toDate,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size) {

      Page<TransactionResponse> result =
          transactionService.getTransactions(
              walletId, status, fromDate, toDate, search, page, size);
      return ResponseEntity.ok(result);
    }

    /**
     * Reverses a completed transaction by creating a compensating ledger entry.
     */
    @PostMapping("/{id}/reverse")
    public ResponseEntity<TransactionResponse> reverseTransaction(@PathVariable UUID id) {
      TransactionResponse response = transactionService.reverseTransaction(id);
      return ResponseEntity.ok(response);
    }
}