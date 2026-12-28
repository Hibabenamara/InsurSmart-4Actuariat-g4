import { Component, ElementRef, HostListener, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, forkJoin, merge, switchMap, timer } from 'rxjs';
import { AppNotification } from '../../models/notification.model';
import { NotificationService } from '../../services/notification.service';
import { ToastService } from '../../services/toast.service';

const REFRESH_MS = 15_000;

/** Cloche du bandeau : n'existe que lorsque l'utilisateur est connecte (voir app.component.html). */
@Component({
    selector: 'app-notification-bell',
    standalone: true,
    imports: [CommonModule],
    templateUrl: './notification-bell.component.html',
    styleUrl: './notification-bell.component.css'
})
export class NotificationBellComponent {
    private readonly service = inject(NotificationService);
    private readonly toast = inject(ToastService);
    private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

    readonly notifications = signal<AppNotification[]>([]);
    readonly unread = signal(0);
    readonly open = signal(false);
    readonly offline = signal(false);

    private readonly reload = new Subject<void>();
    /** Identifiants deja vus ; null avant le premier chargement (pas de toast pour l'historique). */
    private seen: Set<number> | null = null;

    constructor() {
        // switchMap annule la requete precedente : une vieille reponse n'ecrase pas un etat plus recent
        merge(timer(0, REFRESH_MS), this.reload).pipe(
            switchMap(() => forkJoin({ list: this.service.mine(), unread: this.service.unreadCount() }).pipe(
                catchError(() => {
                    this.offline.set(true);
                    return EMPTY;
                })
            )),
            takeUntilDestroyed()
        ).subscribe(({ list, unread }) => {
            this.offline.set(false);
            this.announce(list);
            this.notifications.set(list);
            this.unread.set(unread);
        });
    }

    toggle(): void {
        this.open.update(v => !v);
        if (this.open()) this.reload.next();
    }

    markRead(n: AppNotification): void {
        if (n.read) return;
        this.service.markRead(n.id).subscribe({
            next: () => this.reload.next(),
            error: () => this.toast.error('Impossible de marquer la notification comme lue.')
        });
    }

    markAllRead(): void {
        this.service.markAllRead().subscribe({
            next: () => this.reload.next(),
            error: () => this.toast.error('Impossible de marquer les notifications comme lues.')
        });
    }

    @HostListener('document:click', ['$event'])
    closeOnOutsideClick(event: Event): void {
        if (!this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
    }

    @HostListener('document:keydown.escape')
    close(): void {
        this.open.set(false);
    }

    private announce(list: AppNotification[]): void {
        const seen = this.seen;
        if (seen) {
            const fresh = list.filter(n => !n.read && !seen.has(n.id));
            if (fresh.length === 1) this.toast.info(`Nouvelle notification : ${fresh[0].title}`);
            if (fresh.length > 1) this.toast.info(`${fresh.length} nouvelles notifications`);
        }
        this.seen = new Set(list.map(n => n.id));
    }
}
