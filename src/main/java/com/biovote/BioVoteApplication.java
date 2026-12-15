package com.biovote;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BioVoteApplication {

    public static void main(String[] args) {
        SpringApplication.run(BioVoteApplication.class, args);
    }
}
