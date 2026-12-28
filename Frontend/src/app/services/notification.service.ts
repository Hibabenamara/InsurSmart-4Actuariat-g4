import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
    NotificationCreate,
    NotificationItem,
    UnreadCount
} from '../models/notification.model';
import { AuthService } from './auth.service';

export type NotificationApiTarget = '' | 'http://localhost:8086' | 'http://localhost:8085';

@Injectable({ providedIn: 'root' })
export class NotificationService {
    private readonly http = inject(HttpClient);
    private readonly auth = inject(AuthService);

    /** '' = proxy Angular/Nginx (/api -> Gateway 8086) */
    readonly apiTarget = signal<NotificationApiTarget>('');

    private get baseUrl(): string {
        return `${this.apiTarget()}/api/notifications`;
    }

    /**
     * notification-service lit X-User-Id / X-User-Role.
     * On envoie aussi Authorization: Bearer pour la compatibilite future Keycloak.
     */
    private headers(): HttpHeaders {
        const user = this.auth.user();
        const token = this.auth.token();
        let h = new HttpHeaders();
        if (user?.sub) {
            h = h.set('X-User-Id', user.sub);
        }
        if (user?.primaryRole) {
            h = h.set('X-User-Role', user.primaryRole);
        }
        if (token) {
            h = h.set('Authorization', `Bearer ${token}`);
        }
        return h;
    }

    hello(): Observable<string> {
        return this.http.get(`${this.baseUrl}/hello`, { responseType: 'text' });
    }

    myNotifications(unreadOnly?: boolean): Observable<NotificationItem[]> {
        let params = new HttpParams();
        if (unreadOnly === true) {
            params = params.set('unread', 'true');
        }
        return this.http.get<NotificationItem[]>(`${this.baseUrl}/me`, {
            headers: this.headers(),
            params
        });
    }

    unreadCount(): Observable<UnreadCount> {
        return this.http.get<UnreadCount>(`${this.baseUrl}/me/unread-count`, {
            headers: this.headers()
        });
    }

    allNotifications(type?: string): Observable<NotificationItem[]> {
        let params = new HttpParams();
        if (type && type.trim()) {
            params = params.set('type', type.trim());
        }
        return this.http.get<NotificationItem[]>(this.baseUrl, {
            headers: this.headers(),
            params
        });
    }

    markRead(id: number): Observable<NotificationItem> {
        return this.http.patch<NotificationItem>(`${this.baseUrl}/${id}/read`, {}, {
            headers: this.headers()
        });
    }

    markAllRead(): Observable<void> {
        return this.http.patch<void>(`${this.baseUrl}/me/read-all`, {}, {
            headers: this.headers()
        });
    }

    create(body: NotificationCreate): Observable<NotificationItem> {
        return this.http.post<NotificationItem>(this.baseUrl, body, {
            headers: this.headers()
        });
    }

    delete(id: number): Observable<void> {
        return this.http.delete<void>(`${this.baseUrl}/${id}`, {
            headers: this.headers()
        });
    }
}
