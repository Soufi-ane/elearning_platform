package com.elearn.api.bbb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.elearn.api.config.BbbProperties;
import com.elearn.api.exception.BbbIntegrationException;

class BbbChecksumSignerTest {
  private BbbProperties properties;
  private BbbChecksumSigner signer;

  @BeforeEach
  void setUp() {
    properties = new BbbProperties();
    properties.setBaseUrl("https://bbb.example.com/bigbluebutton/api/");
    properties.setSecret("top-secret-key");
    properties.setChecksumAlgorithm("SHA-256");
    signer = new BbbChecksumSigner(properties);
  }

  @Test
  void buildQueryStringEncodesValuesAndSkipsBlanks() {
    Map<String, String> params = new LinkedHashMap<>();
    params.put("meetingID", "room-1");
    params.put("name", "Algorithms & Data");
    params.put("welcome", "   ");
    params.put("empty", null);

    String query = signer.buildQueryString(params);

    assertEquals("meetingID=room-1&name=Algorithms+%26+Data", query);
  }

  @Test
  void computeChecksumMatchesExpectedSha256() throws Exception {
    String query = "meetingID=room-1";
    String expected = digest("SHA-256", "isMeetingRunning" + query + "top-secret-key");

    String actual = signer.computeChecksum("isMeetingRunning", query);

    assertEquals(expected, actual);
    assertEquals(64, actual.length());
  }

  @Test
  void buildSignedUrlNormalizesTrailingSlash() {
    Map<String, String> params = Map.of("meetingID", "m-42");

    String url = signer.buildSignedUrl("isMeetingRunning", params);

    assertTrue(
      url.startsWith("https://bbb.example.com/bigbluebutton/api/isMeetingRunning?")
    );
    assertFalse(url.contains("//isMeetingRunning"));
    assertTrue(url.contains("meetingID=m-42&checksum="));
  }

  @Test
  void computeChecksumThrowsOnUnsupportedAlgorithm() {
    properties.setChecksumAlgorithm("INVALID-ALG");

    assertThrows(
      BbbIntegrationException.class,
      () -> signer.computeChecksum("create", "meetingID=1")
    );
  }

  private String digest(String alg, String payload) throws Exception {
    MessageDigest md = MessageDigest.getInstance(alg);
    byte[] hash = md.digest(payload.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(hash);
  }
}
