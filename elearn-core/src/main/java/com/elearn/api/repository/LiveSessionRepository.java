package com.elearn.api.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.elearn.api.entity.DepartmentName;
import com.elearn.api.entity.LiveSession;
import com.elearn.api.entity.LiveSessionStatus;

public interface LiveSessionRepository extends JpaRepository<LiveSession, String> {

  Optional<LiveSession> findByMeetingId(String meetingId);

  List<LiveSession> findAllByOrderByCreatedAtDesc();

  List<LiveSession> findByElementIdOrderByCreatedAtDesc(String elementId);

  List<LiveSession> findByHostIdOrderByCreatedAtDesc(String hostId);

  List<LiveSession> findByStatusOrderByStartedAtDesc(LiveSessionStatus status);

  List<LiveSession> findByDepartmentAndYearAndSemesterOrderByCreatedAtDesc(
    DepartmentName department,
    int year,
    int semester
  );

  boolean existsByElementIdAndStatus(
    String elementId,
    LiveSessionStatus status
  );
}
