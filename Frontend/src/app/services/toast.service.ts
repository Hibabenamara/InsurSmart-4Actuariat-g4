import { Injectable, signal } from '@angular/core';

export type ToastKind = 'success' | 'error' | 'info';

export interface Toast {
    id: number;
    kind: ToastKind;
    message: string;
}

/** Notifications "toast" partagees par tous les onglets : elles apparaissent puis disparaissent seules. */
@Injectable({ providedIn: 'root' })
export class ToastService {
    readonly toasts = signal<Toast[]>([]);
    private nextId = 1;

    success(message: string): void { this.show('success', message); }
    error(message: string): void { this.show('error', message, 7000); }
    info(message: string): void { this.show('info', message); }

    dismiss(id: number): void {
        this.toasts.update(list => list.filter(t => t.id !== id));
    }

    private show(kind: ToastKind, message: string, durationMs = 4500): void {
        const toast: Toast = { id: this.nextId++, kind, message };
        this.toasts.update(list => [...list.slice(-3), toast]);   // 4 toasts maximum a l'ecran
        setTimeout(() => this.dismiss(toast.id), durationMs);
    }
}