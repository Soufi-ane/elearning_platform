package com.elearn.api.bbb;

import java.util.List;

public class BbbModels {

  public record CreateMeetingCommand(
    String meetingId,
    String name,
    String attendeePassword,
    String moderatorPassword,
    boolean record,
    boolean muteOnStart,
    int maxParticipants,
    String logoutUrl,
    String welcomeMessage
  ) {}

  public record JoinMeetingCommand(
    String meetingId,
    String fullName,
    String userId,
    String password,
    boolean moderator
  ) {}

  public record BbbAttendee(
    String userId,
    String fullName,
    String role,
    boolean presenter,
    boolean listeningOnly,
    boolean hasJoinedVoice,
    boolean hasVideo
  ) {}

  public record BbbMeetingInfo(
    String meetingId,
    String meetingName,
    boolean running,
    boolean recording,
    int participantCount,
    int moderatorCount,
    List<BbbAttendee> attendees
  ) {}

  public record BbbRecording(
    String recordId,
    String meetingId,
    String name,
    String state,
    long startTime,
    long endTime,
    int participants,
    String playbackUrl,
    int lengthMinutes
  ) {}
}
