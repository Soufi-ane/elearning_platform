package com.elearn.api.bbb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.elearn.api.bbb.BbbModels.BbbMeetingInfo;
import com.elearn.api.bbb.BbbModels.BbbRecording;
import com.elearn.api.exception.BbbIntegrationException;

class BbbXmlParserTest {
  private BbbXmlParser parser;

  @BeforeEach
  void setUp() {
    parser = new BbbXmlParser();
  }

  @Test
  void parseRunningReturnsTrueForActiveMeeting() {
    String xml = "<response><returncode>SUCCESS</returncode>"
      + "<running>true</running></response>";

    assertTrue(parser.parseRunning(xml));
  }

  @Test
  void parseAndValidateThrowsWithMessageKeyOnFailure() {
    String xml = "<response><returncode>FAILED</returncode>"
      + "<messageKey>notFound</messageKey>"
      + "<message>We could not find a meeting with that meeting ID</message>"
      + "</response>";

    BbbIntegrationException ex = assertThrows(
      BbbIntegrationException.class,
      () -> parser.parseAndValidate(xml)
    );

    assertEquals("notFound", ex.getBbbMessageKey());
    assertTrue(ex.getMessage().contains("could not find"));
  }

  @Test
  void parseMeetingInfoExtractsAttendeesAndCounts() {
    String xml = "<response>"
      + "<returncode>SUCCESS</returncode>"
      + "<meetingID>elearn-1</meetingID>"
      + "<meetingName>Java Concurrency</meetingName>"
      + "<running>true</running>"
      + "<recording>true</recording>"
      + "<participantCount>2</participantCount>"
      + "<moderatorCount>1</moderatorCount>"
      + "<attendees>"
      + "<attendee>"
      + "<userID>u-1</userID>"
      + "<fullName>Prof Test</fullName>"
      + "<role>MODERATOR</role>"
      + "<isPresenter>true</isPresenter>"
      + "<isListeningOnly>false</isListeningOnly>"
      + "<hasJoinedVoice>true</hasJoinedVoice>"
      + "<hasVideo>true</hasVideo>"
      + "</attendee>"
      + "</attendees>"
      + "</response>";

    BbbMeetingInfo info = parser.parseMeetingInfo(xml);

    assertEquals("elearn-1", info.meetingId());
    assertEquals("Java Concurrency", info.meetingName());
    assertTrue(info.running());
    assertTrue(info.recording());
    assertEquals(2, info.participantCount());
    assertEquals(1, info.moderatorCount());
    assertEquals(1, info.attendees().size());
    assertEquals("MODERATOR", info.attendees().get(0).role());
    assertFalse(info.attendees().get(0).listeningOnly());
  }

  @Test
  void parseRecordingsExtractsPlaybackDetails() {
    String xml = "<response>"
      + "<returncode>SUCCESS</returncode>"
      + "<recordings>"
      + "<recording>"
      + "<recordID>rec-99</recordID>"
      + "<meetingID>elearn-1</meetingID>"
      + "<name>Lecture 1</name>"
      + "<state>published</state>"
      + "<startTime>1700000000000</startTime>"
      + "<endTime>1700003600000</endTime>"
      + "<participants>18</participants>"
      + "<playback><format>"
      + "<url>https://bbb.example.com/playback/rec-99</url>"
      + "<length>60</length>"
      + "</format></playback>"
      + "</recording>"
      + "</recordings>"
      + "</response>";

    List<BbbRecording> recordings = parser.parseRecordings(xml);

    assertEquals(1, recordings.size());
    assertEquals("rec-99", recordings.get(0).recordId());
    assertEquals("https://bbb.example.com/playback/rec-99",
      recordings.get(0).playbackUrl());
    assertEquals(60, recordings.get(0).lengthMinutes());
  }

  @Test
  void parseRejectsDoctypeDeclarations() {
    String xxe = "<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>"
      + "<response><returncode>SUCCESS</returncode></response>";

    assertThrows(
      BbbIntegrationException.class,
      () -> parser.parseAndValidate(xxe)
    );
  }
}
