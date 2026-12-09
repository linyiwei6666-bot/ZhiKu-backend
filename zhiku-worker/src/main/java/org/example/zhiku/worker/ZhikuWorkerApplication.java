package org.example.zhiku.worker;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "org.example.zhiku")
@MapperScan("org.example.zhiku.common.dao")
public class ZhikuWorkerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZhikuWorkerApplication.class, args);
    }
}
