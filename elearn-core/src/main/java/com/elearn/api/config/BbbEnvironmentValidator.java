package com.elearn.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;

@Component
public class BbbEnvironmentValidator {
  private static final Logger LOG =
    LoggerFactory.getLogger(BbbEnvironmentValidator.class);

  private final BbbProperties properties;
  private final String environment;

  public BbbEnvironmentValidator(
    BbbProperties properties,
    @Value("${app.environment:local}") String environment
  ) {
    this.properties = properties;
    this.environment = environment;
  }

  @PostConstruct
  public void validate() {
    boolean isProd = "production".equalsIgnoreCase(environment)
      || "prod".equalsIgnoreCase(environment);

    if (properties.isMockEnabled()) {
      if (isProd) {
        LOG.warn(
          "BigBlueButton is running in MOCK mode in production environment"
        );
      } else {
        LOG.info("BigBlueButton mock mode enabled for {} environment", environment);
      }
      return;
    }

    if (properties.getBaseUrl() == null || properties.getBaseUrl().isBlank()) {
      throw new IllegalStateException("BBB_BASE_URL must be configured");
    }

    if (properties.getSecret() == null || properties.getSecret().isBlank()) {
      throw new IllegalStateException("BBB_SECRET must be configured");
    }

    if (isProd) {
      if ("change-me".equals(properties.getSecret())) {
        throw new IllegalStateException(
          "BBB_SECRET cannot use the default placeholder in production"
        );
      }
      if (!properties.getBaseUrl().startsWith("https://")) {
        throw new IllegalStateException(
          "BBB_BASE_URL must use HTTPS in production"
        );
      }
    }

    LOG.info(
      "BigBlueButton client configured for {} using {}",
      environment,
      properties.getBaseUrl()
    );
  }
}
