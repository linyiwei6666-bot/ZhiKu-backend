package org.example.zhiku;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ZhiKuApplication {

	public static void main(String[] args) {
		SpringApplication.run(ZhiKuApplication.class, args);
	}

}
