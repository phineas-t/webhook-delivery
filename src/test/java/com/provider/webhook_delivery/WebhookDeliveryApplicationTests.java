package com.provider.webhook_delivery;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class WebhookDeliveryApplicationTests {

	@Test
	void contextLoads() {
	}

}
