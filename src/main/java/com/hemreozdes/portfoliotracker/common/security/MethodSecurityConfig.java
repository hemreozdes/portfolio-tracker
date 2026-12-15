package com.hemreozdes.portfoliotracker.common.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Enables method-level authorization (@PreAuthorize).
 * Without this, @PreAuthorize is ignored WITHOUT ANY ERROR and authorization is silently off.
 * That is why the integration test proves it is on with denyAll().
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class MethodSecurityConfig {
}