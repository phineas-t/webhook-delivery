package com.provider.webhook_delivery;

import org.springframework.boot.SpringApplication;

public class TestWebhookDeliveryApplication {

	public static void main(String[] args) {
		SpringApplication.from(WebhookDeliveryApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
