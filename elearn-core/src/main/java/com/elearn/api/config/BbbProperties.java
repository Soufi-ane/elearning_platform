package com.elearn.api.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "bbb")
public class BbbProperties {
  private String baseUrl;
  private String secret;
  private String defaultLogoutUrl;
  private String checksumAlgorithm = "SHA-256";
  private int connectTimeoutSeconds = 10;
  private int readTimeoutSeconds = 15;
  private boolean recordByDefault = true;
  private boolean mockEnabled = false;
}
