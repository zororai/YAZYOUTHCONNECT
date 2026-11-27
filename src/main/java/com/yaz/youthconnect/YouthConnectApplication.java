package com.yaz.youthconnect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Youth Connect API. Scheduling replaces Celery beat (medication reminders). */
@SpringBootApplication
@EnableScheduling
public class YouthConnectApplication {

	public static void main(String[] args) {
		SpringApplication.run(YouthConnectApplication.class, args);
	}

}
