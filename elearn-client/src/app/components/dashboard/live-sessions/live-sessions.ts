import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { LiveSessionsService } from './live-sessions.service';
import { LoginService } from '../../login/login.service';
import {
  Element,
  LiveSession,
  LiveSessionJoinResponse,
  LiveSessionStatus,
  Role,
  SessionParticipant,
  SessionRecording
} from '../../../models/models';

@Component({
  selector: 'app-live-sessions',
  imports: [FormsModule, DatePipe],
  templateUrl: './live-sessions.html'
})
export class LiveSessions implements OnInit {
  private liveService: LiveSessionsService = inject(LiveSessionsService);
  private loginService = inject(LoginService);

  user = this.loginService.userProfile()!;
  sessions = signal<LiveSession[]>([]);
  elements = signal<Element[]>([]);
  participants = signal<SessionParticipant[]>([]);
  recordings = signal<SessionRecording[]>([]);
  selectedSessionId = signal<string | null>(null);
  loading = signal(false);
  error = signal<string | null>(null);
  mockJoinUrl = signal<string | null>(null);
  showForm = signal(false);

  title = '';
  description = '';
  elementId = '';
  groupName = '';
  recordable = true;
  muteOnStart = true;
  startImmediately = true;

  get canHost(): boolean {
    const r = String(this.user?.role);
    return r === Role.ADMIN || r === Role.TEACHER;
  }

  ngOnInit(): void {
    this.loadSessions();
    if (this.canHost) {
      this.liveService.getManageableElements().subscribe({
        next: (data: Element[]) => {
          this.elements.set(data);
          if (data.length > 0 && !this.elementId) {
            this.elementId = data[0].id;
          }
        }
      });
    }
  }

  loadSessions(): void {
    this.loading.set(true);
    this.error.set(null);
    this.liveService.getSessions().subscribe({
      next: (data: LiveSession[]) => {
        this.sessions.set(data);
        this.loading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err?.error?.message || 'Failed to load sessions');
        this.loading.set(false);
      }
    });
  }

  create(): void {
    if (!this.title.trim() || !this.elementId) {
      this.error.set('Title and element are required');
      return;
    }
    this.error.set(null);
    this.liveService
      .createSession({
        title: this.title.trim(),
        description: this.description.trim() || undefined,
        elementId: this.elementId,
        groupName: this.groupName.trim() || undefined,
        recordable: this.recordable,
        muteOnStart: this.muteOnStart,
        startImmediately: this.startImmediately
      })
      .subscribe({
        next: () => {
          this.title = '';
          this.description = '';
          this.groupName = '';
          this.showForm.set(false);
          this.loadSessions();
        },
        error: (err: HttpErrorResponse) => {
          this.error.set(err?.error?.message || 'Could not create session');
        }
      });
  }

  start(id: string): void {
    this.liveService.startSession(id).subscribe({
      next: () => this.loadSessions(),
      error: (err: HttpErrorResponse) => {
        this.error.set(err?.error?.message || 'Failed to start');
      }
    });
  }

  join(id: string): void {
    this.error.set(null);
    this.mockJoinUrl.set(null);
    this.liveService.joinSession(id).subscribe({
      next: (res: LiveSessionJoinResponse) => {
        this.loadSessions();
        if (res.mockMode) {
          this.mockJoinUrl.set(res.joinUrl);
        } else {
          window.open(res.joinUrl, '_blank', 'noopener');
        }
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err?.error?.message || 'Cannot join session');
      }
    });
  }

  end(id: string): void {
    this.liveService.endSession(id).subscribe({
      next: () => this.loadSessions(),
      error: (err: HttpErrorResponse) => {
        this.error.set(err?.error?.message || 'Failed to end');
      }
    });
  }

  cancel(id: string): void {
    this.liveService.cancelSession(id).subscribe({
      next: () => this.loadSessions(),
      error: (err: HttpErrorResponse) => {
        this.error.set(err?.error?.message || 'Failed to cancel');
      }
    });
  }

  inspect(session: LiveSession): void {
    if (this.selectedSessionId() === session.id) {
      this.selectedSessionId.set(null);
      return;
    }
    this.selectedSessionId.set(session.id);
    this.recordings.set([]);
    this.participants.set([]);
    this.liveService.getRecordings(session.id).subscribe({
      next: (data: SessionRecording[]) => this.recordings.set(data)
    });
    if (session.canManage) {
      this.liveService.getParticipants(session.id).subscribe({
        next: (data: SessionParticipant[]) => this.participants.set(data)
      });
    }
  }

  isLive(s: LiveSession): boolean {
    return s.status === LiveSessionStatus.LIVE;
  }

  isScheduled(s: LiveSession): boolean {
    return s.status === LiveSessionStatus.SCHEDULED;
  }
}
