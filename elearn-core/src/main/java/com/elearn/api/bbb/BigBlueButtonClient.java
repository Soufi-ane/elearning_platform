package com.elearn.api.bbb;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import com.elearn.api.bbb.BbbModels.BbbMeetingInfo;
import com.elearn.api.bbb.BbbModels.BbbRecording;
import com.elearn.api.bbb.BbbModels.CreateMeetingCommand;
import com.elearn.api.bbb.BbbModels.JoinMeetingCommand;
import com.elearn.api.config.BbbProperties;
import com.elearn.api.exception.BbbIntegrationException;

@Component
public class BigBlueButtonClient {
  private final HttpClient httpClient;
  private final BbbProperties properties;
  private final BbbChecksumSigner signer;
  private final BbbXmlParser parser;

  public BigBlueButtonClient(
    @Qualifier("bbbHttpClient") HttpClient httpClient,
    BbbProperties properties,
    BbbChecksumSigner signer,
    BbbXmlParser parser
  ) {
    this.httpClient = httpClient;
    this.properties = properties;
    this.signer = signer;
    this.parser = parser;
  }

  public void createMeeting(CreateMeetingCommand command) {
    if (properties.isMockEnabled()) {
      return;
    }
    Map<String, String> params = new LinkedHashMap<>();
    params.put("meetingID", command.meetingId());
    params.put("name", command.name());
    params.put("attendeePW", command.attendeePassword());
    params.put("moderatorPW", command.moderatorPassword());
    params.put("record", String.valueOf(command.record()));
    params.put("muteOnStart", String.valueOf(command.muteOnStart()));
    params.put("logoutURL", command.logoutUrl());
    if (command.maxParticipants() > 0) {
      params.put("maxParticipants", String.valueOf(command.maxParticipants()));
    }
    if (command.welcomeMessage() != null && !command.welcomeMessage().isBlank()) {
      params.put("welcome", command.welcomeMessage());
    }
    String url = signer.buildSignedUrl("create", params);
    String body = sendGet(url);
    parser.parseAndValidate(body);
  }

  public String buildJoinUrl(JoinMeetingCommand command) {
    Map<String, String> params = new LinkedHashMap<>();
    params.put("meetingID", command.meetingId());
    params.put("fullName", command.fullName());
    params.put("userID", command.userId());
    params.put("password", command.password());
    params.put("role", command.moderator() ? "MODERATOR" : "VIEWER");
    params.put("redirect", "true");
    return signer.buildSignedUrl("join", params);
  }

  public boolean isMeetingRunning(String meetingId) {
    if (properties.isMockEnabled()) {
      return true;
    }
    Map<String, String> params = Map.of("meetingID", meetingId);
    String url = signer.buildSignedUrl("isMeetingRunning", params);
    return parser.parseRunning(sendGet(url));
  }

  public BbbMeetingInfo getMeetingInfo(
    String meetingId,
    String moderatorPassword
  ) {
    if (properties.isMockEnabled()) {
      return new BbbMeetingInfo(
        meetingId,
        "Mock Session",
        true,
        properties.isRecordByDefault(),
        0,
        1,
        Collections.emptyList()
      );
    }
    Map<String, String> params = new LinkedHashMap<>();
    params.put("meetingID", meetingId);
    params.put("password", moderatorPassword);
    String url = signer.buildSignedUrl("getMeetingInfo", params);
    return parser.parseMeetingInfo(sendGet(url));
  }

  public void endMeeting(String meetingId, String moderatorPassword) {
    if (properties.isMockEnabled()) {
      return;
    }
    Map<String, String> params = new LinkedHashMap<>();
    params.put("meetingID", meetingId);
    params.put("password", moderatorPassword);
    String url = signer.buildSignedUrl("end", params);
    parser.parseAndValidate(sendGet(url));
  }

  public List<BbbRecording> getRecordings(String meetingId) {
    if (properties.isMockEnabled()) {
      return Collections.emptyList();
    }
    Map<String, String> params = Map.of("meetingID", meetingId);
    String url = signer.buildSignedUrl("getRecordings", params);
    return parser.parseRecordings(sendGet(url));
  }

  private String sendGet(String url) {
    HttpRequest request = HttpRequest.newBuilder()
      .uri(URI.create(url))
      .timeout(Duration.ofSeconds(properties.getReadTimeoutSeconds()))
      .GET()
      .build();
    try {
      HttpResponse<String> response = httpClient.send(
        request,
        HttpResponse.BodyHandlers.ofString()
      );
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        throw new BbbIntegrationException(
          "BigBlueButton HTTP error: " + response.statusCode()
        );
      }
      return response.body();
    } catch (IOException ex) {
      throw new BbbIntegrationException(
        "Unable to reach BigBlueButton server",
        ex
      );
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new BbbIntegrationException(
        "BigBlueButton request interrupted",
        ex
      );
    }
  }
}
