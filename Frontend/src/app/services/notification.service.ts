import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppNotification, NotificationCreate } from '../models/notification.model';
import { AuthService } from './auth.service';

export type NotificationApiTarget = '' | 'http://localhost:8086' | 'http://localhost:8085';

@Injectable({ providedIn: 'root' })
export class NotificationService {
    private readonly http = inject(HttpClient);
    private readonly auth = inject(AuthService);

    /** '' = proxy Angular/Nginx (/api -> Gateway 8086) */
    readonly apiTarget = signal<NotificationApiTarget>('');

    private get api(): string {
        return `${this.apiTarget()}/api/notifications`;
    }

    /** Jeton Keycloak envoye a notification-service (Authorization: Bearer ...) */
    private authHeaders(): HttpHeaders {
        const token = this.auth.token();
        return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders();
    }

    hello(): Observable<string> {
        return this.http.get(`${this.api}/hello`, { responseType: 'text' });
    }

    mine(unreadOnly?: boolean): Observable<AppNotification[]> {
        let params = new HttpParams();
        if (unreadOnly === true) {
            params = params.set('unread', 'true');
        }
        return this.http.get<AppNotification[]>(`${this.api}/me`, { headers: this.authHeaders(), params })
            .pipe(map(list => list.map(n => ({ ...n, createdAt: asUtc(n.createdAt) }))));
    }

    unreadCount(): Observable<number> {
        return this.http.get<{ unread: number }>(`${this.api}/me/unread-count`, { headers: this.authHeaders() })
            .pipe(map(r => r.unread));
    }

    allNotifications(type?: string): Observable<AppNotification[]> {
        let params = new HttpParams();
        if (type && type.trim()) {
            params = params.set('type', type.trim());
        }
        return this.http.get<AppNotification[]>(this.api, { headers: this.authHeaders(), params })
            .pipe(map(list => list.map(n => ({ ...n, createdAt: asUtc(n.createdAt) }))));
    }

    create(body: NotificationCreate): Observable<AppNotification> {
        return this.http.post<AppNotification>(this.api, body, { headers: this.authHeaders() })
            .pipe(map(n => ({ ...n, createdAt: asUtc(n.createdAt) })));
    }

    markRead(id: number): Observable<unknown> {
        return this.http.patch(`${this.api}/${id}/read`, null, { headers: this.authHeaders() });
    }

    markAllRead(): Observable<unknown> {
        return this.http.patch(`${this.api}/me/read-all`, null, { headers: this.authHeaders() });
    }

    delete(id: number): Observable<void> {
        return this.http.delete<void>(`${this.api}/${id}`, { headers: this.authHeaders() });
    }
}

/** Les dates lues dans MongoDB sont en UTC mais sans fuseau : on l'ajoute pour afficher l'heure locale. */
function asUtc(date: string): string {
    return /(Z|[+-]\d{2}:\d{2})$/.test(date) ? date : `${date}Z`;
}
