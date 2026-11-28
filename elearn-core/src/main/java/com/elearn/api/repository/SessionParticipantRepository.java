package com.elearn.api.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.elearn.api.entity.SessionParticipant;

public interface SessionParticipantRepository extends JpaRepository<SessionParticipant, String> {

  Optional<SessionParticipant> findBySessionIdAndUserId(
    String sessionId,
    String userId
  );

  List<SessionParticipant> findBySessionIdOrderByJoinedAtAsc(String sessionId);

  long countBySessionId(String sessionId);
}
