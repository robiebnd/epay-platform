package zw.epay.core;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class EpayCoreApplication {
    public static void main(String[] args) {
        SpringApplication.run(EpayCoreApplication.class, args);
    }
}
