package com.feedbackbot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class NodeService {
    public static void main(String[] args) {
        SpringApplication.run(NodeService.class, args);
    }
}
