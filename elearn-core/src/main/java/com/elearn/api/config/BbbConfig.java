package com.elearn.api.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BbbProperties.class)
public class BbbConfig {

  @Bean(name = "bbbHttpClient")
  public HttpClient bbbHttpClient(BbbProperties properties) {
    return HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds()))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build();
  }
}
