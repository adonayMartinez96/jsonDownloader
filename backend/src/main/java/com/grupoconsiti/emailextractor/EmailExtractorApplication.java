package com.grupoconsiti.emailextractor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.TimeZone;

/**
 * Main application class for Email JSON Extractor.
 *
 * This application connects to an IMAP email server, extracts JSON attachments
 * from emails, and provides a REST API to download them as ZIP files.
 *
 * @author Grupo Consiti
 * @version 1.0.0
 */
@SpringBootApplication
@EnableAsync
public class EmailExtractorApplication {

    public static void main(String[] args) {
        // Set default timezone to UTC
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

        SpringApplication.run(EmailExtractorApplication.class, args);
    }
}
