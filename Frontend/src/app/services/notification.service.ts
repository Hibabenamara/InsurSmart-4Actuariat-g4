import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { AppNotification } from '../models/notification.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class NotificationService {
    private readonly http = inject(HttpClient);
    private readonly auth = inject(AuthService);

    /** Toujours via le proxy /api (Gateway 8086) */
    private readonly api = '/api/notifications';

    /** Jeton Keycloak envoye a notification-service (Authorization: Bearer ...) */
    private authHeaders(): HttpHeaders {
        const token = this.auth.token();
        return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders();
    }

    mine(): Observable<AppNotification[]> {
        return this.http.get<AppNotification[]>(`${this.api}/me`, { headers: this.authHeaders() })
            .pipe(map(list => list.map(n => ({ ...n, createdAt: asUtc(n.createdAt) }))));
    }

    unreadCount(): Observable<number> {
        return this.http.get<{ unread: number }>(`${this.api}/me/unread-count`, { headers: this.authHeaders() })
            .pipe(map(r => r.unread));
    }

    markRead(id: number): Observable<unknown> {
        return this.http.patch(`${this.api}/${id}/read`, null, { headers: this.authHeaders() });
    }

    markAllRead(): Observable<unknown> {
        return this.http.patch(`${this.api}/me/read-all`, null, { headers: this.authHeaders() });
    }
}

/** Les dates lues dans MongoDB sont en UTC mais sans fuseau : on l'ajoute pour afficher l'heure locale. */
function asUtc(date: string): string {
    return /(Z|[+-]\d{2}:\d{2})$/.test(date) ? date : `${date}Z`;
}
