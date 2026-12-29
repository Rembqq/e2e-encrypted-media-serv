package org.example.e2eencryptedmediaserv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class E2eEncryptedMediaServApplication {

    public static void main(String[] args) {
        SpringApplication.run(E2eEncryptedMediaServApplication.class, args);
    }

}
