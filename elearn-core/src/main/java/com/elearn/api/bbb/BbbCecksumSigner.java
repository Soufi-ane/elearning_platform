package com.elearn.api.bbb;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import com.elearn.api.config.BbbProperties;
import com.elearn.api.exception.BbbIntegrationException;

@Component
public class BbbChecksumSigner {
  private final BbbProperties properties;

  public BbbChecksumSigner(BbbProperties properties) {
    this.properties = properties;
  }

  public String buildQueryString(Map<String, String> params) {
    return params.entrySet().stream()
      .filter(e -> e.getValue() != null && !e.getValue().isBlank())
      .map(e -> encode(e.getKey()) + "=" + encode(e.getValue()))
      .collect(Collectors.joining("&"));
  }

  public String computeChecksum(String action, String queryString) {
    String payload = action + queryString + properties.getSecret();
    try {
      MessageDigest digest = MessageDigest.getInstance(
        properties.getChecksumAlgorithm()
      );
      byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException ex) {
      throw new BbbIntegrationException(
        "Unsupported BBB checksum algorithm: " + properties.getChecksumAlgorithm(), ex
      );
    }
  }

  public String buildSignedUrl(String action, Map<String, String> params) {
    String baseUrl = properties.getBaseUrl();
    if (baseUrl.endsWith("/")) {
      baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
    }
    String query = buildQueryString(params);
    String checksum = computeChecksum(action, query);
    if (query.isEmpty()) {
      return baseUrl + "/" + action + "?checksum=" + checksum;
    }
    return baseUrl + "/" + action + "?" + query + "&checksum=" + checksum;
  }

  private String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}
