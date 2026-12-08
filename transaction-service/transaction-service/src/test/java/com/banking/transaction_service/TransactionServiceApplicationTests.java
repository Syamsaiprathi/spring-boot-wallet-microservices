package com.banking.transaction_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "app.outbox.scheduling.enabled=false")
class TransactionServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
