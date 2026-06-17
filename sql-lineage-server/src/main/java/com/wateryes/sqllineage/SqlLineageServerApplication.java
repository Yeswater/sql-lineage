package com.wateryes.sqllineage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * SQL 血缘分析服务启动类
 *
 * @author wateryes
 */
@SpringBootApplication(scanBasePackages = "com.wateryes.sqllineage")
@EntityScan(basePackages = "com.wateryes.sqllineage.infrastructure.persistence.entity")
@EnableJpaRepositories(basePackages = "com.wateryes.sqllineage.infrastructure.persistence.repository")
public class SqlLineageServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(SqlLineageServerApplication.class, args);
    }
}
