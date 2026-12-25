package com.provider.webhook_delivery;

import java.util.TimeZone;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
abstract class IntegrationTestBase {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }
}