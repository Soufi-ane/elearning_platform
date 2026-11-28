package com.elearn.api.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(exclude = "participants")
@ToString(exclude = "participants")
@Table(name = "live_sessions")
public class LiveSession {
  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private String id;

  @Column(nullable = false, unique = true)
  private String meetingId;

  @Column(nullable = false)
  private String title;

  @Column(length = 1000)
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private LiveSessionStatus status;

  @Column(nullable = false)
  private String attendeePassword;

  @Column(nullable = false)
  private String moderatorPassword;

  private boolean recordable;
  private boolean muteOnStart;
  private int maxParticipants;

  private LocalDateTime scheduledStart;
  private LocalDateTime startedAt;
  private LocalDateTime endedAt;
  private LocalDateTime createdAt;

  @Enumerated(EnumType.STRING)
  private DepartmentName department;

  private int year;
  private int semester;
  private String groupName;

  @ManyToOne
  @JoinColumn(name = "element_id", nullable = false)
  private Element element;

  @ManyToOne
  @JoinColumn(name = "host_id", nullable = false)
  private User host;

  @ManyToOne
  @JoinColumn(name = "day_plan_id")
  private DayPlan dayPlan;

  @OneToMany(
    mappedBy = "session",
    cascade = CascadeType.ALL,
    orphanRemoval = true
  )
  private List<SessionParticipant> participants = new ArrayList<>();

  @PrePersist
  public void onCreate() {
    if (this.createdAt == null) {
      this.createdAt = LocalDateTime.now();
    }
    if (this.status == null) {
      this.status = LiveSessionStatus.SCHEDULED;
    }
  }
}
