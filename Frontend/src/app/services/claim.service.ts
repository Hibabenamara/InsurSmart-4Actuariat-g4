import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ClaimRequest,
  ClaimResponse,
  DecisionRequest,
  DocumentResponse,
  HistoryResponse
} from '../models/claim.model';
import { AuthService } from './auth.service';

export type ApiTarget = '' | 'http://localhost:8086' | 'http://localhost:8083';

@Injectable({ providedIn: 'root' })
export class ClaimService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  readonly apiTarget = signal<ApiTarget>('');

  private get baseUrl(): string {
    return `${this.apiTarget()}/api/claims`;
  }

  private authHeaders(): HttpHeaders {
    const token = this.auth.token();
    return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders();
  }

  hello(): Observable<string> {
    return this.http.get(`${this.baseUrl}/hello`, { responseType: 'text' });
  }

  list(): Observable<ClaimResponse[]> {
    return this.http.get<ClaimResponse[]>(this.baseUrl, { headers: this.authHeaders() });
  }

  get(id: number): Observable<ClaimResponse> {
    return this.http.get<ClaimResponse>(`${this.baseUrl}/${id}`, { headers: this.authHeaders() });
  }

  create(req: ClaimRequest): Observable<ClaimResponse> {
    return this.http.post<ClaimResponse>(this.baseUrl, req, { headers: this.authHeaders() });
  }

  uploadDocument(id: number, file: File): Observable<DocumentResponse> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<DocumentResponse>(`${this.baseUrl}/${id}/documents`, form, {
      headers: this.authHeaders()
    });
  }

  review(id: number, comment?: string): Observable<ClaimResponse> {
    return this.http.patch<ClaimResponse>(
      `${this.baseUrl}/${id}/review`,
      comment ? { comment } : {},
      { headers: this.authHeaders() }
    );
  }

  decide(id: number, req: DecisionRequest): Observable<ClaimResponse> {
    return this.http.patch<ClaimResponse>(`${this.baseUrl}/${id}/decision`, req, {
      headers: this.authHeaders()
    });
  }

  history(id: number): Observable<HistoryResponse[]> {
    return this.http.get<HistoryResponse[]>(`${this.baseUrl}/${id}/history`, {
      headers: this.authHeaders()
    });
  }
}
