package com.wateryes.sqllineage;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * SQL 血缘分析服务启动类
 *
 * @author wateryes
 */
@SpringBootApplication(scanBasePackages = "com.wateryes.sqllineage")
@MapperScan(basePackages = {
    "com.wateryes.sqllineage.infrastructure.persistence.mapper",
    "com.wateryes.sqllineage.infrastructure.ai.persistence.mapper",
    "com.wateryes.sqllineage.infrastructure.iam.persistence.mapper"
})
@EnableScheduling
public class SqlLineageServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(SqlLineageServerApplication.class, args);
    }
}
