package com.wateryes.integration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
        "com.wateryes.easyexcel",
        "com.wateryes.sqllineage",
        "com.wateryes.integration"
})
@EntityScan(basePackages = {
        "com.wateryes.easyexcel",
        "com.wateryes.sqllineage.entity",
        "com.wateryes.integration"
})
@EnableJpaRepositories(basePackages = {
        "com.wateryes.sqllineage.repository",
        "com.wateryes.integration"
})
public class IntegrationSdkApplication {

    public static void main(String[] args) {
        SpringApplication.run(IntegrationSdkApplication.class, args);
    }
}
