package com.banking.transaction_service.client;

import java.math.BigDecimal;

public record WalletOperationRequest(BigDecimal amount) {}
