import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { NotificationService } from '../../services/notification.service';
import { ToastService } from '../../services/toast.service';
import { AppNotification, NotificationChannel, NotificationCreate } from '../../models/notification.model';

@Component({
    selector: 'app-notification-panel',
    standalone: true,
    imports: [CommonModule, FormsModule],
    templateUrl: './notification-panel.component.html',
    styleUrl: '../../app.component.css'
})
export class NotificationPanelComponent implements OnInit {
    readonly auth = inject(AuthService);
    private readonly notificationService = inject(NotificationService);
    private readonly toast = inject(ToastService);

    readonly notifications = signal<AppNotification[]>([]);
    readonly unreadCount = signal<number>(0);
    readonly loading = signal<boolean>(false);
    readonly errorMsg = signal<string | null>(null);

    readonly isAdmin = computed(() => this.auth.user()?.primaryRole === 'ADMIN');

    unreadOnly = false;
    viewAllAdmin = false;
    typeFilter = '';

    // Formulaire de test (ADMIN uniquement : POST /api/notifications)
    newNotif: NotificationCreate = {
        userId: '',
        type: 'CLAIM_CREATED',
        title: 'Notification de test',
        message: 'Votre dossier sinistre a bien été mis à jour.',
        channel: 'IN_APP'
    };

    readonly channels: NotificationChannel[] = ['IN_APP', 'EMAIL'];

    ngOnInit(): void {
        this.newNotif.userId = this.auth.user()?.sub ?? '';
        this.refresh();
    }

    refresh(): void {
        this.errorMsg.set(null);
        this.loading.set(true);

        this.notificationService.unreadCount().subscribe({
            next: count => this.unreadCount.set(count),
            error: () => this.unreadCount.set(0)
        });

        const req = (this.isAdmin() && this.viewAllAdmin)
            ? this.notificationService.allNotifications(this.typeFilter)
            : this.notificationService.mine(this.unreadOnly);

        req.subscribe({
            next: list => {
                this.notifications.set(list);
                this.loading.set(false);
            },
            error: err => {
                this.loading.set(false);
                this.errorMsg.set(this.extractError(err));
            }
        });
    }

    toggleUnreadFilter(value: boolean): void {
        this.unreadOnly = value;
        this.refresh();
    }

    toggleAdminView(value: boolean): void {
        this.viewAllAdmin = value;
        this.refresh();
    }

    markAsRead(item: AppNotification): void {
        this.notificationService.markRead(item.id).subscribe({
            next: () => {
                this.toast.info(`Notification #${item.id} marquée comme lue.`);
                this.refresh();
            },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    markAllAsRead(): void {
        this.notificationService.markAllRead().subscribe({
            next: () => {
                this.toast.success('Toutes vos notifications ont été marquées comme lues.');
                this.refresh();
            },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    deleteNotification(item: AppNotification): void {
        this.notificationService.delete(item.id).subscribe({
            next: () => {
                this.toast.info(`Notification #${item.id} supprimée.`);
                this.refresh();
            },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    createTest(): void {
        if (!this.newNotif.userId.trim() || !this.newNotif.title.trim() || !this.newNotif.message.trim()) {
            this.toast.error('Veuillez remplir userId, titre et message.');
            return;
        }
        this.notificationService.create(this.newNotif).subscribe({
            next: created => {
                this.toast.success(`Notification #${created.id} créée (${created.type}).`);
                this.refresh();
            },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    typeBadgeClass(type: string): string {
        if (type.includes('APPROVED') || type.includes('ACTIVATED')) return 'badge-approved';
        if (type.includes('REJECTED')) return 'badge-rejected';
        if (type.includes('CREATED') || type.includes('REQUESTED')) return 'badge-pending';
        return 'badge-review';
    }

    private extractError(err: unknown): string {
        const e = err as { status?: number; error?: { detail?: string; message?: string }; message?: string };
        const status = e?.status ? `[HTTP ${e.status}] ` : '';
        const detail = typeof e?.error?.detail === 'string'
            ? e.error.detail
            : e?.error?.message || (typeof e?.error === 'string' ? e.error : '') || e?.message;
        return `${status}${detail || 'Erreur reseau ou notification-service indisponible'}`;
    }
}
