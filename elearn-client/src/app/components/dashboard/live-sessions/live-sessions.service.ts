import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Element,
  LiveSession,
  LiveSessionCreatePayload,
  LiveSessionJoinResponse,
  LiveSessionStatus,
  SessionParticipant,
  SessionRecording
} from '../../../models/models';

@Injectable({ providedIn: 'root' })
export class LiveSessionsService {
  private url = '/api/live-sessions';

  constructor(private http: HttpClient) {}

  getSessions(status?: LiveSessionStatus): Observable<LiveSession[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<LiveSession[]>(this.url, {
      params,
      withCredentials: true
    });
  }

  getManageableElements(): Observable<Element[]> {
    return this.http.get<Element[]>('/api/modules/elements', {
      withCredentials: true
    });
  }

  createSession(payload: LiveSessionCreatePayload): Observable<LiveSession> {
    return this.http.post<LiveSession>(this.url, payload, {
      withCredentials: true
    });
  }

  startSession(id: string): Observable<LiveSession> {
    return this.http.post<LiveSession>(
      `${this.url}/${id}/start`,
      {},
      { withCredentials: true }
    );
  }

  joinSession(id: string): Observable<LiveSessionJoinResponse> {
    return this.http.post<LiveSessionJoinResponse>(
      `${this.url}/${id}/join`,
      {},
      { withCredentials: true }
    );
  }

  endSession(id: string): Observable<LiveSession> {
    return this.http.post<LiveSession>(
      `${this.url}/${id}/end`,
      {},
      { withCredentials: true }
    );
  }

  cancelSession(id: string): Observable<LiveSession> {
    return this.http.post<LiveSession>(
      `${this.url}/${id}/cancel`,
      {},
      { withCredentials: true }
    );
  }

  getParticipants(id: string): Observable<SessionParticipant[]> {
    return this.http.get<SessionParticipant[]>(
      `${this.url}/${id}/participants`,
      { withCredentials: true }
    );
  }

  getRecordings(id: string): Observable<SessionRecording[]> {
    return this.http.get<SessionRecording[]>(
      `${this.url}/${id}/recordings`,
      { withCredentials: true }
    );
  }
}
