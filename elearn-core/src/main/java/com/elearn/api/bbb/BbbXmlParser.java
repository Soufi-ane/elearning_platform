package com.elearn.api.bbb;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import com.elearn.api.bbb.BbbModels.BbbAttendee;
import com.elearn.api.bbb.BbbModels.BbbMeetingInfo;
import com.elearn.api.bbb.BbbModels.BbbRecording;
import com.elearn.api.exception.BbbIntegrationException;

@Component
public class BbbXmlParser {

  public Document parseAndValidate(String xml) {
    Document doc = parseDocument(xml);
    Element root = doc.getDocumentElement();
    String returnCode = getText(root, "returncode");
    if (!"SUCCESS".equalsIgnoreCase(returnCode)) {
      String message = getText(root, "message");
      String messageKey = getText(root, "messageKey");
      String errorText = message != null && !message.isBlank()
        ? message
        : "BigBlueButton API returned FAILED";
      throw new BbbIntegrationException(errorText, messageKey);
    }
    return doc;
  }

  public boolean parseRunning(String xml) {
    Document doc = parseAndValidate(xml);
    String running = getText(doc.getDocumentElement(), "running");
    return Boolean.parseBoolean(running);
  }

  public BbbMeetingInfo parseMeetingInfo(String xml) {
    Document doc = parseAndValidate(xml);
    Element root = doc.getDocumentElement();
    List<BbbAttendee> attendees = new ArrayList<>();
    NodeList attendeeNodes = root.getElementsByTagName("attendee");

    for (int i = 0; i < attendeeNodes.getLength(); i++) {
      Element node = (Element) attendeeNodes.item(i);
      attendees.add(new BbbAttendee(
        getText(node, "userID"),
        getText(node, "fullName"),
        getText(node, "role"),
        Boolean.parseBoolean(getText(node, "isPresenter")),
        Boolean.parseBoolean(getText(node, "isListeningOnly")),
        Boolean.parseBoolean(getText(node, "hasJoinedVoice")),
        Boolean.parseBoolean(getText(node, "hasVideo"))
      ));
    }

    return new BbbMeetingInfo(
      getText(root, "meetingID"),
      getText(root, "meetingName"),
      Boolean.parseBoolean(getText(root, "running")),
      Boolean.parseBoolean(getText(root, "recording")),
      parseInt(getText(root, "participantCount")),
      parseInt(getText(root, "moderatorCount")),
      attendees
    );
  }

  public List<BbbRecording> parseRecordings(String xml) {
    Document doc = parseAndValidate(xml);
    Element root = doc.getDocumentElement();
    List<BbbRecording> recordings = new ArrayList<>();
    NodeList recordingNodes = root.getElementsByTagName("recording");

    for (int i = 0; i < recordingNodes.getLength(); i++) {
      Element node = (Element) recordingNodes.item(i);
      String playbackUrl = null;
      int length = 0;
      NodeList formats = node.getElementsByTagName("format");
      if (formats.getLength() > 0) {
        Element format = (Element) formats.item(0);
        playbackUrl = getText(format, "url");
        length = parseInt(getText(format, "length"));
      }
      recordings.add(new BbbRecording(
        getText(node, "recordID"),
        getText(node, "meetingID"),
        getText(node, "name"),
        getText(node, "state"),
        parseLong(getText(node, "startTime")),
        parseLong(getText(node, "endTime")),
        parseInt(getText(node, "participants")),
        playbackUrl,
        length
      ));
    }
    return recordings;
  }

  private Document parseDocument(String xml) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature(
        "http://apache.org/xml/features/disallow-doctype-decl",
        true
      );
      factory.setFeature(
        "http://xml.org/sax/features/external-general-entities",
        false
      );
      factory.setFeature(
        "http://xml.org/sax/features/external-parameter-entities",
        false
      );
      factory.setXIncludeAware(false);
      factory.setExpandEntityReferences(false);
      DocumentBuilder builder = factory.newDocumentBuilder();
      byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
      return builder.parse(new ByteArrayInputStream(bytes));
    } catch (Exception ex) {
      throw new BbbIntegrationException(
        "Failed to parse BigBlueButton XML response",
        ex
      );
    }
  }

  private String getText(Element parent, String tagName) {
    NodeList list = parent.getElementsByTagName(tagName);
    if (list.getLength() == 0 || list.item(0) == null) {
      return "";
    }
    return list.item(0).getTextContent().trim();
  }

  private int parseInt(String value) {
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException ex) {
      return 0;
    }
  }

  private long parseLong(String value) {
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException ex) {
      return 0L;
    }
  }
}
