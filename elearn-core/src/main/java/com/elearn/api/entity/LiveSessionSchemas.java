package com.elearn.api.entity;

import java.time.LocalDateTime;
import java.util.List;
import com.elearn.api.bbb.BbbModels.BbbAttendee;
import com.elearn.api.bbb.BbbModels.BbbRecording;
import com.elearn.api.entity.Schemas.ElementResponse;
import com.elearn.api.entity.Schemas.UserBaseResponse;

public class LiveSessionSchemas {

  public record LiveSessionCreateRequest(
    String title,
    String description,
    String elementId,
    String dayPlanId,
    String groupName,
    LocalDateTime scheduledStart,
    Boolean recordable,
    Boolean muteOnStart,
    Integer maxParticipants,
    Boolean startImmediately
  ) {}

  public record LiveSessionResponse(
    String id,
    String meetingId,
    String title,
    String description,
    LiveSessionStatus status,
    boolean recordable,
    boolean muteOnStart,
    int maxParticipants,
    LocalDateTime scheduledStart,
    LocalDateTime startedAt,
    LocalDateTime endedAt,
    LocalDateTime createdAt,
    DepartmentName department,
    int year,
    int semester,
    String groupName,
    String dayPlanId,
    ElementResponse element,
    UserBaseResponse host,
    long participantCount,
    boolean canManage
  ) {
    public LiveSessionResponse(
      LiveSession session,
      long participantCount,
      boolean canManage
    ) {
      this(
        session.getId(),
        session.getMeetingId(),
        session.getTitle(),
        session.getDescription(),
        session.getStatus(),
        session.isRecordable(),
        session.isMuteOnStart(),
        session.getMaxParticipants(),
        session.getScheduledStart(),
        session.getStartedAt(),
        session.getEndedAt(),
        session.getCreatedAt(),
        session.getDepartment(),
        session.getYear(),
        session.getSemester(),
        session.getGroupName(),
        session.getDayPlan() != null ? session.getDayPlan().getId() : null,
        new ElementResponse(session.getElement()),
        new UserBaseResponse(session.getHost()),
        participantCount,
        canManage
      );
    }
  }

  public record LiveSessionJoinResponse(
    String sessionId,
    String meetingId,
    String joinUrl,
    String role,
    boolean mockMode
  ) {}

  public record SessionParticipantResponse(
    String id,
    UserBaseResponse user,
    LocalDateTime joinedAt,
    LocalDateTime lastJoinedAt,
    int joinCount,
    boolean moderator
  ) {
    public SessionParticipantResponse(SessionParticipant participant) {
      this(
        participant.getId(),
        new UserBaseResponse(participant.getUser()),
        participant.getJoinedAt(),
        participant.getLastJoinedAt(),
        participant.getJoinCount(),
        participant.isModerator()
      );
    }
  }

  public record LiveSessionLiveStatusResponse(
    String sessionId,
    LiveSessionStatus status,
    boolean running,
    boolean recording,
    int activeParticipants,
    int activeModerators,
    List<BbbAttendee> attendees
  ) {}

  public record SessionRecordingResponse(
    String recordId,
    String meetingId,
    String name,
    String state,
    long startTime,
    long endTime,
    int participants,
    String playbackUrl,
    int lengthMinutes
  ) {
    public SessionRecordingResponse(BbbRecording rec) {
      this(
        rec.recordId(),
        rec.meetingId(),
        rec.name(),
        rec.state(),
        rec.startTime(),
        rec.endTime(),
        rec.participants(),
        rec.playbackUrl(),
        rec.lengthMinutes()
      );
    }
  }
}
