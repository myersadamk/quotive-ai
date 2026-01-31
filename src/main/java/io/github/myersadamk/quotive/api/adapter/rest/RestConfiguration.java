package io.github.myersadamk.quotive.api.adapter.rest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Configuration for REST API layer.
 * Enabled when:
 * - Spring Web MVC dependencies are on the classpath
 * - quoteiq.rest.enabled=true (default: true)
 */
@Configuration
@ConditionalOnClass(DispatcherServlet.class)
@ConditionalOnProperty(prefix = "quoteiq.rest", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RestConfiguration {}
