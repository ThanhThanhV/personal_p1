package com.xdp;

import com.xdp.lib.annotation.EnableStringTrim;
import com.xdp.lib.annotation.GlobalException;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.xdp"})
@EnableScheduling
@EnableStringTrim
@GlobalException
@EnableAsync
@EnableJpaRepositories({"com.xdp"})
@EntityScan(basePackages = {"com.xdp"})
@OpenAPIDefinition(info = @Info(title = "erp-accounting-service-v2", version = "0.1", description = "Quản lý kế toán"))
public class    Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }


}
