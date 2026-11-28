package com.elearn.api.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.elearn.api.bbb.BbbModels.BbbMeetingInfo;
import com.elearn.api.bbb.BbbModels.CreateMeetingCommand;
import com.elearn.api.bbb.BbbModels.JoinMeetingCommand;
import com.elearn.api.bbb.BigBlueButtonClient;
import com.elearn.api.config.BbbProperties;
import com.elearn.api.entity.DayPlan;
import com.elearn.api.entity.Element;
import com.elearn.api.entity.LiveSession;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionCreateRequest;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionJoinResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionLiveStatusResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionResponse;
import com.elearn.api.entity.LiveSessionSchemas.SessionParticipantResponse;
import com.elearn.api.entity.LiveSessionSchemas.SessionRecordingResponse;
import com.elearn.api.entity.LiveSessionStatus;
import com.elearn.api.entity.Module;
import com.elearn.api.entity.Role;
import com.elearn.api.entity.SessionParticipant;
import com.elearn.api.entity.User;
import com.elearn.api.exception.BadRequestException;
import com.elearn.api.exception.BbbIntegrationException;
import com.elearn.api.exception.ResourceNotFoundException;
import com.elearn.api.repository.DayPlanRepository;
import com.elearn.api.repository.ElementRepository;
import com.elearn.api.repository.LiveSessionRepository;
import com.elearn.api.repository.SessionParticipantRepository;

@Service
public class LiveSessionService {
  private static final SecureRandom RANDOM = new SecureRandom();

  private final LiveSessionRepository sessionRepository;
  private final SessionParticipantRepository participantRepository;
  private final ElementRepository elementRepository;
  private final DayPlanRepository dayPlanRepository;
  private final BigBlueButtonClient bbbClient;
  private final BbbProperties bbbProperties;

  public LiveSessionService(
    LiveSessionRepository sessionRepository,
    SessionParticipantRepository participantRepository,
    ElementRepository elementRepository,
    DayPlanRepository dayPlanRepository,
    BigBlueButtonClient bbbClient,
    BbbProperties bbbProperties
  ) {
    this.sessionRepository = sessionRepository;
    this.participantRepository = participantRepository;
    this.elementRepository = elementRepository;
    this.dayPlanRepository = dayPlanRepository;
    this.bbbClient = bbbClient;
    this.bbbProperties = bbbProperties;
  }

  @Transactional
  public LiveSessionResponse createSession(
    LiveSessionCreateRequest request,
    User user
  ) {
    if (request.title() == null || request.title().isBlank()) {
      throw new BadRequestException("Session title is required");
    }
    if (request.elementId() == null || request.elementId().isBlank()) {
      throw new BadRequestException("Element is required");
    }

    Element element = elementRepository.findById(request.elementId())
      .orElseThrow(() -> new ResourceNotFoundException("Element not found"));

    verifyCanManageElement(element, user);

    DayPlan dayPlan = null;
    if (request.dayPlanId() != null && !request.dayPlanId().isBlank()) {
      dayPlan = dayPlanRepository.findById(request.dayPlanId())
        .orElseThrow(() -> new ResourceNotFoundException("DayPlan not found"));
    }

    Module module = element.getModule();
    String groupName = normalizeGroupName(request.groupName(), dayPlan);

    LiveSession session = new LiveSession();
    session.setMeetingId(generateMeetingId(element.getId()));
    session.setTitle(request.title().trim());
    session.setDescription(request.description());
    session.setStatus(LiveSessionStatus.SCHEDULED);
    session.setAttendeePassword(generateSecretToken());
    session.setModeratorPassword(generateSecretToken());
    session.setRecordable(
      request.recordable() != null
        ? request.recordable()
        : bbbProperties.isRecordByDefault()
    );
    session.setMuteOnStart(
      request.muteOnStart() != null ? request.muteOnStart() : true
    );
    session.setMaxParticipants(
      request.maxParticipants() != null && request.maxParticipants() > 0
        ? request.maxParticipants()
        : 0
    );
    session.setScheduledStart(
      request.scheduledStart() != null
        ? request.scheduledStart()
        : LocalDateTime.now()
    );
    session.setDepartment(module.getDepartment());
    session.setYear(module.getYear());
    session.setSemester(module.getSemester());
    session.setGroupName(groupName);
    session.setElement(element);
    session.setHost(user);
    session.setDayPlan(dayPlan);

    LiveSession saved = sessionRepository.save(session);

    if (Boolean.TRUE.equals(request.startImmediately())) {
      saved = launchMeetingOnBbb(saved);
    }

    return toResponse(saved, user);
  }

  @Transactional
  public LiveSessionResponse startSession(String sessionId, User user) {
    LiveSession session = findSessionOrThrow(sessionId);
    verifyCanManageSession(session, user);

    if (session.getStatus() == LiveSessionStatus.ENDED
      || session.getStatus() == LiveSessionStatus.CANCELLED) {
      throw new BadRequestException("Cannot start an ended or cancelled session");
    }

    LiveSession updated = launchMeetingOnBbb(session);
    return toResponse(updated, user);
  }

  @Transactional
  public LiveSessionJoinResponse joinSession(String sessionId, User user) {
    LiveSession session = findSessionOrThrow(sessionId);
    boolean moderator = canManageSession(session, user);

    if (!moderator) {
      verifyStudentAccess(session, user);
    }

    if (session.getStatus() == LiveSessionStatus.ENDED
      || session.getStatus() == LiveSessionStatus.CANCELLED) {
      throw new BadRequestException("This session is no longer active");
    }

    if (session.getStatus() == LiveSessionStatus.SCHEDULED) {
      if (moderator) {
        session = launchMeetingOnBbb(session);
      } else {
        throw new BadRequestException(
          "The teacher has not started this session yet"
        );
      }
    } else if (!bbbClient.isMeetingRunning(session.getMeetingId())) {
      if (moderator) {
        session = launchMeetingOnBbb(session);
      } else {
        throw new BadRequestException(
          "Waiting for the teacher to open the classroom"
        );
      }
    }

    recordParticipantJoin(session, user, moderator);

    String fullName = (user.getFirstName() + " " + user.getLastName()).trim();
    String password = moderator
      ? session.getModeratorPassword()
      : session.getAttendeePassword();

    String joinUrl = bbbClient.buildJoinUrl(new JoinMeetingCommand(
      session.getMeetingId(),
      fullName,
      user.getId(),
      password,
      moderator
    ));

    return new LiveSessionJoinResponse(
      session.getId(),
      session.getMeetingId(),
      joinUrl,
      moderator ? "MODERATOR" : "VIEWER",
      bbbProperties.isMockEnabled()
    );
  }

  @Transactional
  public LiveSessionResponse endSession(String sessionId, User user) {
    LiveSession session = findSessionOrThrow(sessionId);
    verifyCanManageSession(session, user);

    if (session.getStatus() == LiveSessionStatus.LIVE) {
      try {
        bbbClient.endMeeting(
          session.getMeetingId(),
          session.getModeratorPassword()
        );
      } catch (BbbIntegrationException ex) {
        if (!"notFound".equalsIgnoreCase(ex.getBbbMessageKey())) {
          throw ex;
        }
      }
    }

    session.setStatus(LiveSessionStatus.ENDED);
    session.setEndedAt(LocalDateTime.now());
    LiveSession saved = sessionRepository.save(session);
    return toResponse(saved, user);
  }

  @Transactional
  public LiveSessionResponse cancelSession(String sessionId, User user) {
    LiveSession session = findSessionOrThrow(sessionId);
    verifyCanManageSession(session, user);

    if (session.getStatus() != LiveSessionStatus.SCHEDULED) {
      throw new BadRequestException("Only scheduled sessions can be cancelled");
    }

    session.setStatus(LiveSessionStatus.CANCELLED);
    LiveSession saved = sessionRepository.save(session);
    return toResponse(saved, user);
  }

  public List<LiveSessionResponse> getSessionsForUser(
    User user,
    String elementId,
    LiveSessionStatus status
  ) {
    List<LiveSession> baseList;

    if (user.getRole() == Role.ADMIN) {
      baseList = elementId != null && !elementId.isBlank()
        ? sessionRepository.findByElementIdOrderByCreatedAtDesc(elementId)
        : sessionRepository.findAllByOrderByCreatedAtDesc();
    } else if (user.getRole() == Role.TEACHER) {
      List<LiveSession> all = elementId != null && !elementId.isBlank()
        ? sessionRepository.findByElementIdOrderByCreatedAtDesc(elementId)
        : sessionRepository.findAllByOrderByCreatedAtDesc();
      baseList = all.stream()
        .filter(s -> canManageSession(s, user))
        .toList();
    } else {
      List<LiveSession> scoped = sessionRepository
        .findByDepartmentAndYearAndSemesterOrderByCreatedAtDesc(
          user.getDepartment(),
          user.getYear(),
          user.getSemester()
        );
      baseList = scoped.stream()
        .filter(s -> matchesStudentGroup(s, user))
        .filter(s -> elementId == null
          || elementId.isBlank()
          || s.getElement().getId().equals(elementId))
        .toList();
    }

    return baseList.stream()
      .filter(s -> status == null || s.getStatus() == status)
      .map(s -> toResponse(s, user))
      .toList();
  }

  public LiveSessionResponse getSessionById(String sessionId, User user) {
    LiveSession session = findSessionOrThrow(sessionId);
    if (!canManageSession(session, user)) {
      verifyStudentAccess(session, user);
    }
    return toResponse(session, user);
  }

  @Transactional
  public LiveSessionLiveStatusResponse getLiveStatus(
    String sessionId,
    User user
  ) {
    LiveSession session = findSessionOrThrow(sessionId);
    if (!canManageSession(session, user)) {
      verifyStudentAccess(session, user);
    }

    if (session.getStatus() != LiveSessionStatus.LIVE) {
      return new LiveSessionLiveStatusResponse(
        session.getId(),
        session.getStatus(),
        false,
        false,
        0,
        0,
        Collections.emptyList()
      );
    }

    boolean running = bbbClient.isMeetingRunning(session.getMeetingId());
    if (!running) {
      session.setStatus(LiveSessionStatus.ENDED);
      session.setEndedAt(LocalDateTime.now());
      sessionRepository.save(session);
      return new LiveSessionLiveStatusResponse(
        session.getId(),
        session.getStatus(),
        false,
        false,
        0,
        0,
        Collections.emptyList()
      );
    }

    BbbMeetingInfo info = bbbClient.getMeetingInfo(
      session.getMeetingId(),
      session.getModeratorPassword()
    );
    return new LiveSessionLiveStatusResponse(
      session.getId(),
      session.getStatus(),
      info.running(),
      info.recording(),
      info.participantCount(),
      info.moderatorCount(),
      info.attendees()
    );
  }

  public List<SessionParticipantResponse> getParticipants(
    String sessionId,
    User user
  ) {
    LiveSession session = findSessionOrThrow(sessionId);
    verifyCanManageSession(session, user);
    return participantRepository
      .findBySessionIdOrderByJoinedAtAsc(sessionId)
      .stream()
      .map(SessionParticipantResponse::new)
      .toList();
  }

  public List<SessionRecordingResponse> getRecordings(
    String sessionId,
    User user
  ) {
    LiveSession session = findSessionOrThrow(sessionId);
    if (!canManageSession(session, user)) {
      verifyStudentAccess(session, user);
    }
    return bbbClient.getRecordings(session.getMeetingId())
      .stream()
      .map(SessionRecordingResponse::new)
      .toList();
  }

  private LiveSession launchMeetingOnBbb(LiveSession session) {
    String welcome = "Welcome to "
      + session.getElement().getName()
      + " - "
      + session.getTitle();

    bbbClient.createMeeting(new CreateMeetingCommand(
      session.getMeetingId(),
      session.getTitle(),
      session.getAttendeePassword(),
      session.getModeratorPassword(),
      session.isRecordable(),
      session.isMuteOnStart(),
      session.getMaxParticipants(),
      bbbProperties.getDefaultLogoutUrl(),
      welcome
    ));

    session.setStatus(LiveSessionStatus.LIVE);
    if (session.getStartedAt() == null) {
      session.setStartedAt(LocalDateTime.now());
    }
    return sessionRepository.save(session);
  }

  private void recordParticipantJoin(
    LiveSession session,
    User user,
    boolean moderator
  ) {
    LocalDateTime now = LocalDateTime.now();
    SessionParticipant participant = participantRepository
      .findBySessionIdAndUserId(session.getId(), user.getId())
      .orElseGet(() -> {
        SessionParticipant created = new SessionParticipant();
        created.setSession(session);
        created.setUser(user);
        created.setJoinedAt(now);
        created.setJoinCount(0);
        return created;
      });
    participant.setLastJoinedAt(now);
    participant.setJoinCount(participant.getJoinCount() + 1);
    participant.setModerator(moderator);
    participantRepository.save(participant);
  }

  private LiveSession findSessionOrThrow(String sessionId) {
    return sessionRepository.findById(sessionId)
      .orElseThrow(() -> new ResourceNotFoundException("Live session not found"));
  }

  private void verifyCanManageElement(Element element, User user) {
    if (user.getRole() == Role.ADMIN) {
      return;
    }
    if (user.getRole() == Role.TEACHER
      && element.getTeacher() != null
      && element.getTeacher().getId().equals(user.getId())) {
      return;
    }
    throw new BadRequestException(
      "You are not authorized to host sessions for this element"
    );
  }

  private boolean canManageSession(LiveSession session, User user) {
    if (user.getRole() == Role.ADMIN) {
      return true;
    }
    if (user.getRole() != Role.TEACHER) {
      return false;
    }
    boolean isHost = session.getHost() != null
      && session.getHost().getId().equals(user.getId());
    boolean isElementTeacher = session.getElement() != null
      && session.getElement().getTeacher() != null
      && session.getElement().getTeacher().getId().equals(user.getId());
    return isHost || isElementTeacher;
  }

  private void verifyCanManageSession(LiveSession session, User user) {
    if (!canManageSession(session, user)) {
      throw new BadRequestException(
        "You are not authorized to manage this live session"
      );
    }
  }

  private void verifyStudentAccess(LiveSession session, User user) {
    boolean sameScope = session.getDepartment() == user.getDepartment()
      && session.getYear() == user.getYear()
      && session.getSemester() == user.getSemester()
      && matchesStudentGroup(session, user);
    if (!sameScope) {
      throw new BadRequestException(
        "You are not enrolled in the group for this live session"
      );
    }
  }

  private boolean matchesStudentGroup(LiveSession session, User user) {
    if (session.getGroupName() == null || session.getGroupName().isBlank()) {
      return true;
    }
    return user.getGroupName() != null
      && session.getGroupName().equalsIgnoreCase(user.getGroupName());
  }

  private String normalizeGroupName(String groupName, DayPlan dayPlan) {
    if (groupName != null && !groupName.isBlank()) {
      return groupName.trim().toUpperCase();
    }
    if (dayPlan != null
      && dayPlan.getGroupName() != null
      && !dayPlan.getGroupName().isBlank()) {
      return dayPlan.getGroupName().trim().toUpperCase();
    }
    return null;
  }

  private String generateMeetingId(String elementId) {
    String prefix = elementId.length() >= 8
      ? elementId.substring(0, 8)
      : elementId;
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    return "elearn-" + prefix + "-" + suffix;
  }

  private String generateSecretToken() {
    byte[] bytes = new byte[12];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private LiveSessionResponse toResponse(LiveSession session, User user) {
    long count = participantRepository.countBySessionId(session.getId());
    return new LiveSessionResponse(
      session,
      count,
      canManageSession(session, user)
    );
  }
}
