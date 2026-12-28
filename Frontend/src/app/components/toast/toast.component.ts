import { Component, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';

@Component({
    selector: 'app-toast',
    standalone: true,
    template: `
        <div class="toast-stack" aria-live="polite">
            @for (t of toastService.toasts(); track t.id) {
                <div [class]="'toast toast-' + t.kind" role="status">
                    <span class="toast-icon">{{ t.kind === 'success' ? '✓' : t.kind === 'error' ? '!' : 'i' }}</span>
                    <span class="toast-text">{{ t.message }}</span>
                    <button type="button" class="toast-close" (click)="toastService.dismiss(t.id)" aria-label="Fermer">×</button>
                </div>
            }
        </div>
    `,
    styles: [`
        .toast-stack {
            position: fixed;
            right: 24px;
            bottom: 24px;
            z-index: 1000;
            display: flex;
            flex-direction: column;
            gap: 10px;
            max-width: 380px;
        }
        .toast {
            display: flex;
            align-items: flex-start;
            gap: 12px;
            padding: 12px 14px;
            background: #13233a;
            color: #eef1f5;
            border-radius: 10px;
            border-left: 4px solid #e8a33d;
            box-shadow: 0 10px 28px rgba(19, 35, 58, 0.28);
            font-family: "Plus Jakarta Sans", system-ui, sans-serif;
            font-size: 0.88rem;
            animation: arrive 0.25s ease-out both;
        }
        .toast-success { border-left-color: #5fbf8f; }
        .toast-error { border-left-color: #e0796f; background: #3b1714; }
        .toast-icon {
            width: 20px;
            height: 20px;
            border-radius: 50%;
            border: 1px solid currentColor;
            display: grid;
            place-items: center;
            font-size: 0.72rem;
            font-weight: 700;
            flex-shrink: 0;
            opacity: 0.85;
        }
        .toast-text { flex: 1; line-height: 1.45; }
        .toast-close {
            border: none;
            background: none;
            color: inherit;
            opacity: 0.7;
            font-size: 1.1rem;
            line-height: 1;
            padding: 0 2px;
        }
        .toast-close:hover { opacity: 1; }
        @keyframes arrive {
            from { opacity: 0; transform: translateY(10px); }
            to { opacity: 1; transform: none; }
        }
        @media (prefers-reduced-motion: reduce) {
            .toast { animation: none; }
        }
    `]
})
export class ToastComponent {
    readonly toastService = inject(ToastService);
}