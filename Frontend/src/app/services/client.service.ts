import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
    ClientRequest,
    ClientResponse,
    ClientStatus,
    PageResponse
} from '../models/client.model';
import { AuthService } from './auth.service';

export type ClientApiTarget = '' | 'http://localhost:8086' | 'http://localhost:8081';

@Injectable({ providedIn: 'root' })
export class ClientService {
    private readonly http = inject(HttpClient);
    private readonly auth = inject(AuthService);

    readonly apiTarget = signal<ClientApiTarget>('');

    private get baseUrl(): string {
        return `${this.apiTarget()}/api/clients`;
    }

    private authHeaders(): HttpHeaders {
        const token = this.auth.token();
        return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders();
    }

    hello(): Observable<string> {
        return this.http.get(`${this.baseUrl}/hello`, { responseType: 'text' });
    }

    getAll(): Observable<ClientResponse[]> {
        return this.http.get<ClientResponse[]>(this.baseUrl, { headers: this.authHeaders() });
    }

    search(q: string, page = 0, size = 10): Observable<PageResponse<ClientResponse>> {
        const params = new HttpParams().set('q', q).set('page', page).set('size', size);
        return this.http.get<PageResponse<ClientResponse>>(`${this.baseUrl}/search`, {
            headers: this.authHeaders(),
            params
        });
    }

    getById(id: number): Observable<ClientResponse> {
        return this.http.get<ClientResponse>(`${this.baseUrl}/${id}`, { headers: this.authHeaders() });
    }

    getByKeycloakUserId(keycloakUserId: string): Observable<ClientResponse> {
        return this.http.get<ClientResponse>(`${this.baseUrl}/keycloak/${keycloakUserId}`, {
            headers: this.authHeaders()
        });
    }

    create(req: ClientRequest): Observable<ClientResponse> {
        return this.http.post<ClientResponse>(this.baseUrl, req, { headers: this.authHeaders() });
    }

    update(id: number, req: ClientRequest): Observable<ClientResponse> {
        return this.http.put<ClientResponse>(`${this.baseUrl}/${id}`, req, {
            headers: this.authHeaders()
        });
    }

    updateStatus(id: number, status: ClientStatus): Observable<ClientResponse> {
        return this.http.patch<ClientResponse>(
            `${this.baseUrl}/${id}/status`,
            { status },
            { headers: this.authHeaders() }
        );
    }

    delete(id: number): Observable<void> {
        return this.http.delete<void>(`${this.baseUrl}/${id}`, { headers: this.authHeaders() });
    }
}