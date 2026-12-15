package com.hemreozdes.portfoliotracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/**
 * Application entry point.
 * UserDetailsServiceAutoConfiguration is excluded on purpose: without our own user store (identity, Sprint 1),
 * Spring Boot would create an in-memory "user" account and print its generated password to the log.
 * That would be both a secret in the log and an unintended login path. Proven by SecurityIntegrationTest K6.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class PortfolioTrackerApplication {

	public static void main(String[] args) {
		SpringApplication.run(PortfolioTrackerApplication.class, args);
	}
}