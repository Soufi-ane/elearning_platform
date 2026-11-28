package com.elearn.api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.elearn.api.bbb.BigBlueButtonClient;
import com.elearn.api.config.BbbProperties;
import com.elearn.api.entity.DepartmentName;
import com.elearn.api.entity.Element;
import com.elearn.api.entity.LiveSession;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionCreateRequest;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionJoinResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionLiveStatusResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionResponse;
import com.elearn.api.entity.LiveSessionStatus;
import com.elearn.api.entity.Module;
import com.elearn.api.entity.Role;
import com.elearn.api.entity.SessionParticipant;
import com.elearn.api.entity.User;
import com.elearn.api.exception.BadRequestException;
import com.elearn.api.repository.DayPlanRepository;
import com.elearn.api.repository.ElementRepository;
import com.elearn.api.repository.LiveSessionRepository;
import com.elearn.api.repository.SessionParticipantRepository;

@ExtendWith(MockitoExtension.class)
class LiveSessionServiceTest {
  @Mock
  private LiveSessionRepository sessionRepository;

  @Mock
  private SessionParticipantRepository participantRepository;

  @Mock
  private ElementRepository elementRepository;

  @Mock
  private DayPlanRepository dayPlanRepository;

  @Mock
  private BigBlueButtonClient bbbClient;

  private BbbProperties bbbProperties;
  private LiveSessionService service;

  private DepartmentName department;
  private User teacher;
  private User otherTeacher;
  private User student;
  private Element element;

  @BeforeEach
  void setUp() {
    bbbProperties = new BbbProperties();
    bbbProperties.setDefaultLogoutUrl("http://localhost:4200/dashboard");
    bbbProperties.setRecordByDefault(true);
    bbbProperties.setMockEnabled(false);

    service = new LiveSessionService(
      sessionRepository,
      participantRepository,
      elementRepository,
      dayPlanRepository,
      bbbClient,
      bbbProperties
    );

    department = DepartmentName.values()[0];

    teacher = new User();
    teacher.setId("teacher-1");
    teacher.setFirstName("Karim");
    teacher.setLastName("Alaoui");
    teacher.setRole(Role.TEACHER);

    otherTeacher = new User();
    otherTeacher.setId("teacher-2");
    otherTeacher.setFirstName("Nadia");
    otherTeacher.setLastName("Bennani");
    otherTeacher.setRole(Role.TEACHER);

    student = new User();
    student.setId("student-1");
    student.setFirstName("Soufiane");
    student.setLastName("Jaber");
    student.setRole(Role.STUDENT);
    student.setDepartment(department);
    student.setYear(1);
    student.setSemester(1);
    student.setGroupName("A");

    Module module = new Module("Systems", 1, 1, department);
    module.setId("mod-1");

    element = new Element("Operating Systems", module, teacher);
    element.setId("elem-12345678");
  }

  @Test
  void createSessionWithStartImmediatelyLaunchesMeeting() {
    when(elementRepository.findById("elem-12345678"))
      .thenReturn(Optional.of(element));
    when(sessionRepository.save(any(LiveSession.class)))
      .thenAnswer(inv -> {
        LiveSession s = inv.getArgument(0);
        if (s.getId() == null) {
          s.setId("sess-1");
        }
        return s;
      });
    when(participantRepository.countBySessionId("sess-1")).thenReturn(0L);

    LiveSessionCreateRequest req = new LiveSessionCreateRequest(
      "Process Scheduling",
      "Live lecture",
      "elem-12345678",
      null,
      "a",
      LocalDateTime.now(),
      true,
      true,
      50,
      true
    );

    LiveSessionResponse res = service.createSession(req, teacher);

    assertEquals(LiveSessionStatus.LIVE, res.status());
    assertEquals("A", res.groupName());
    assertNotNull(res.startedAt());
    verify(bbbClient).createMeeting(any());
  }

  @Test
  void createSessionRejectsUnassignedTeacher() {
    when(elementRepository.findById("elem-12345678"))
      .thenReturn(Optional.of(element));

    LiveSessionCreateRequest req = new LiveSessionCreateRequest(
      "Unauthorized Class",
      null,
      "elem-12345678",
      null,
      "A",
      null,
      true,
      true,
      0,
      false
    );

    assertThrows(
      BadRequestException.class,
      () -> service.createSession(req, otherTeacher)
    );
    verify(sessionRepository, never()).save(any());
  }

  @Test
  void studentCannotJoinScheduledSessionBeforeTeacherStarts() {
    LiveSession session = buildSession(LiveSessionStatus.SCHEDULED, "A");
    when(sessionRepository.findById("sess-1")).thenReturn(Optional.of(session));

    assertThrows(
      BadRequestException.class,
      () -> service.joinSession("sess-1", student)
    );
  }

  @Test
  void studentFromDifferentGroupCannotJoinLiveSession() {
    LiveSession session = buildSession(LiveSessionStatus.LIVE, "B");
    when(sessionRepository.findById("sess-1")).thenReturn(Optional.of(session));

    assertThrows(
      BadRequestException.class,
      () -> service.joinSession("sess-1", student)
    );
  }

  @Test
  void eligibleStudentJoinsLiveSessionAndRecordsAttendance() {
    LiveSession session = buildSession(LiveSessionStatus.LIVE, "A");
    when(sessionRepository.findById("sess-1")).thenReturn(Optional.of(session));
    when(bbbClient.isMeetingRunning("elearn-test")).thenReturn(true);
    when(participantRepository.findBySessionIdAndUserId("sess-1", "student-1"))
      .thenReturn(Optional.empty());
    when(bbbClient.buildJoinUrl(any())).thenReturn("https://bbb/join?ok=1");

    LiveSessionJoinResponse res = service.joinSession("sess-1", student);

    assertEquals("VIEWER", res.role());
    assertEquals("https://bbb/join?ok=1", res.joinUrl());
    verify(participantRepository).save(any(SessionParticipant.class));
  }

  @Test
  void endSessionCallsBbbAndMarksEnded() {
    LiveSession session = buildSession(LiveSessionStatus.LIVE, "A");
    when(sessionRepository.findById("sess-1")).thenReturn(Optional.of(session));
    when(sessionRepository.save(any(LiveSession.class)))
      .thenAnswer(inv -> inv.getArgument(0));
    when(participantRepository.countBySessionId("sess-1")).thenReturn(3L);

    LiveSessionResponse res = service.endSession("sess-1", teacher);

    assertEquals(LiveSessionStatus.ENDED, res.status());
    assertNotNull(res.endedAt());
    verify(bbbClient).endMeeting("elearn-test", "mod-pw");
  }

  @Test
  void getLiveStatusTransitionsToEndedWhenBbbMeetingStops() {
    LiveSession session = buildSession(LiveSessionStatus.LIVE, "A");
    when(sessionRepository.findById("sess-1")).thenReturn(Optional.of(session));
    when(bbbClient.isMeetingRunning("elearn-test")).thenReturn(false);

    LiveSessionLiveStatusResponse status = service.getLiveStatus(
      "sess-1",
      teacher
    );

    assertFalse(status.running());
    assertEquals(LiveSessionStatus.ENDED, status.status());
    verify(sessionRepository).save(session);
  }

  private LiveSession buildSession(LiveSessionStatus status, String group) {
    LiveSession session = new LiveSession();
    session.setId("sess-1");
    session.setMeetingId("elearn-test");
    session.setTitle("OS Lecture");
    session.setStatus(status);
    session.setAttendeePassword("att-pw");
    session.setModeratorPassword("mod-pw");
    session.setDepartment(department);
    session.setYear(1);
    session.setSemester(1);
    session.setGroupName(group);
    session.setElement(element);
    session.setHost(teacher);
    return session;
  }
}
