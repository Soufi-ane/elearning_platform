package com.elearn.api.controller;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionCreateRequest;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionJoinResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionLiveStatusResponse;
import com.elearn.api.entity.LiveSessionSchemas.LiveSessionResponse;
import com.elearn.api.entity.LiveSessionSchemas.SessionParticipantResponse;
import com.elearn.api.entity.LiveSessionSchemas.SessionRecordingResponse;
import com.elearn.api.entity.LiveSessionStatus;
import com.elearn.api.entity.User;
import com.elearn.api.service.LiveSessionService;

@RestController
@RequestMapping("/api/v1/live-sessions")
public class LiveSessionController {
  private final LiveSessionService liveSessionService;

  public LiveSessionController(LiveSessionService liveSessionService) {
    this.liveSessionService = liveSessionService;
  }

  @GetMapping
  public List<LiveSessionResponse> getSessions(
    @AuthenticationPrincipal User user,
    @RequestParam(required = false) String elementId,
    @RequestParam(required = false) LiveSessionStatus status
  ) {
    return liveSessionService.getSessionsForUser(user, elementId, status);
  }

  @GetMapping("/{id}")
  public ResponseEntity<LiveSessionResponse> getSession(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.getSessionById(id, user));
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<LiveSessionResponse> createSession(
    @RequestBody LiveSessionCreateRequest request,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(
      liveSessionService.createSession(request, user)
    );
  }

  @PostMapping("/{id}/start")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<LiveSessionResponse> startSession(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.startSession(id, user));
  }

  @PostMapping("/{id}/join")
  public ResponseEntity<LiveSessionJoinResponse> joinSession(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.joinSession(id, user));
  }

  @PostMapping("/{id}/end")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<LiveSessionResponse> endSession(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.endSession(id, user));
  }

  @PostMapping("/{id}/cancel")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public ResponseEntity<LiveSessionResponse> cancelSession(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.cancelSession(id, user));
  }

  @GetMapping("/{id}/live-status")
  public ResponseEntity<LiveSessionLiveStatusResponse> getLiveStatus(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return ResponseEntity.ok(liveSessionService.getLiveStatus(id, user));
  }

  @GetMapping("/{id}/participants")
  @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
  public List<SessionParticipantResponse> getParticipants(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return liveSessionService.getParticipants(id, user);
  }

  @GetMapping("/{id}/recordings")
  public List<SessionRecordingResponse> getRecordings(
    @PathVariable String id,
    @AuthenticationPrincipal User user
  ) {
    return liveSessionService.getRecordings(id, user);
  }
}
