import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from './services/auth.service';
import { ApiTarget, ClaimService } from './services/claim.service';
import {
    ClaimRequest,
    ClaimResponse,
    ClaimStatus,
    HistoryResponse
} from './models/claim.model';
import { ClientPanelComponent } from './components/client-panel/client-panel.component';
import { ContractPanelComponent } from './components/contract-panel/contract-panel.component'; // <-- NOUVEAU
interface RabbitEventStep {
    key: string;
    direction: 'PUBLISH' | 'CONSUME';
    queueOrExchange: string;
    description: string;
    active: boolean;
}

@Component({
    selector: 'app-root',
    standalone: true,
    imports: [CommonModule, FormsModule, ClientPanelComponent, ContractPanelComponent], // <-- MODIFIE
    templateUrl: './app.component.html',
    styleUrl: './app.component.css'
})
export class AppComponent implements OnInit {
    readonly auth = inject(AuthService);
    private readonly claimService = inject(ClaimService);

    readonly helloMessage = signal<string>('Chargement...');
    readonly claims = signal<ClaimResponse[]>([]);
    readonly selectedClaim = signal<ClaimResponse | null>(null);
    readonly history = signal<HistoryResponse[]>([]);
    readonly loading = signal<boolean>(false);
    readonly errorMsg = signal<string | null>(null);
    readonly infoMsg = signal<string | null>(null);
    readonly activeTab = signal<'claims' | 'clients' | 'contracts'>('clients'); // <-- MODIFIE
    // Formulaire de connexion rapide test Keycloak
    loginUsername = 'client1';
    loginPassword = 'client1';

    // Formulaire declaration sinistre
    newClaim: ClaimRequest = {
        contractId: 102,
        incidentDate: new Date().toISOString().slice(0, 10),
        incidentLocation: 'Tunis',
        estimatedDamage: 1800,
        description: ''
    };

    // Actions agent
    reviewComment = 'Dossier pris en charge pour verification';
    decisionReason = '';
    selectedFile: File | null = null;

    readonly apiTarget = this.claimService.apiTarget;

    readonly rabbitSteps = computed<RabbitEventStep[]>(() => {
        const status = this.selectedClaim()?.status;
        return [
            {
                key: 'claim.created',
                direction: 'PUBLISH',
                queueOrExchange: 'exchange insursmart.events',
                description: 'Emis apres commit lors de POST /api/claims (PENDING)',
                active: status !== undefined
            },
            {
                key: 'claim.approved',
                direction: 'PUBLISH',
                queueOrExchange: 'exchange insursmart.events -> compensation.claim-approved',
                description: 'Emis lors de PATCH /decision APPROVED (declenche compensation-service)',
                active: status === 'APPROVED' || status === 'PAID'
            },
            {
                key: 'claim.rejected',
                direction: 'PUBLISH',
                queueOrExchange: 'exchange insursmart.events',
                description: 'Emis lors de PATCH /decision REJECTED',
                active: status === 'REJECTED'
            },
            {
                key: 'compensation.paid',
                direction: 'CONSUME',
                queueOrExchange: 'queue claim.compensation-paid',
                description: 'Consomme par CompensationPaidListener -> passe le sinistre a PAID',
                active: status === 'PAID'
            }
        ];
    });

    async ngOnInit(): Promise<void> {
        const callbackError = await this.auth.handleCallbackIfPresent();
        if (callbackError) {
            this.errorMsg.set(callbackError);
        }
        this.loadHello();
        if (this.auth.isAuthenticated()) {
            this.loadClaims();
        }
    }

    onApiTargetChange(target: ApiTarget): void {
        this.claimService.apiTarget.set(target);
        this.loadHello();
        if (this.auth.isAuthenticated()) {
            this.loadClaims();
        }
    }

    loadHello(): void {
        this.claimService.hello().subscribe({
            next: msg => this.helloMessage.set(msg),
            error: err => this.helloMessage.set(`Indisponible (${this.extractError(err)})`)
        });
    }

    async loginPkce(): Promise<void> {
        this.clearMessages();
        await this.auth.loginWithKeycloakPkce();
    }

    async loginQuick(username?: string, password?: string): Promise<void> {
        this.clearMessages();
        const u = username ?? this.loginUsername;
        const p = password ?? this.loginPassword;
        try {
            await this.auth.loginWithPassword(u, p);
            this.infoMsg.set(`Connecte en tant que ${u}`);
            this.loadClaims();
        } catch (e) {
            this.errorMsg.set(e instanceof Error ? e.message : 'Echec de connexion Keycloak');
        }
    }

    logout(): void {
        this.auth.logout(false);
        this.claims.set([]);
        this.selectedClaim.set(null);
        this.history.set([]);
        this.clearMessages();
    }

    loadClaims(): void {
        this.loading.set(true);
        this.clearMessages();
        this.claimService.list().subscribe({
            next: list => {
                this.claims.set(list);
                this.loading.set(false);
                const current = this.selectedClaim();
                if (current) {
                    const updated = list.find(c => c.id === current.id) ?? null;
                    this.selectedClaim.set(updated);
                    if (updated) this.loadHistory(updated.id);
                } else if (list.length > 0) {
                    this.selectClaim(list[0]);
                }
            },
            error: err => {
                this.loading.set(false);
                this.errorMsg.set(this.extractError(err));
            }
        });
    }

    selectClaim(claim: ClaimResponse): void {
        this.selectedClaim.set(claim);
        this.loadHistory(claim.id);
    }

    loadHistory(id: number): void {
        this.claimService.history(id).subscribe({
            next: items => this.history.set(items),
            error: () => this.history.set([])
        });
    }

    submitClaim(): void {
        this.clearMessages();
        if (!this.newClaim.description.trim()) {
            this.errorMsg.set('Veuillez saisir une description du sinistre.');
            return;
        }
        this.loading.set(true);
        this.claimService.create(this.newClaim).subscribe({
            next: created => {
                this.loading.set(false);
                this.infoMsg.set(`Sinistre #${created.id} declare (evenement RabbitMQ claim.created publie).`);
                this.newClaim.description = '';
                this.selectedClaim.set(created);
                this.loadClaims();
            },
            error: err => {
                this.loading.set(false);
                this.errorMsg.set(this.extractError(err));
            }
        });
    }

    onFileSelected(event: Event): void {
        const input = event.target as HTMLInputElement;
        this.selectedFile = input.files && input.files.length > 0 ? input.files[0] : null;
    }

    uploadFile(): void {
        const claim = this.selectedClaim();
        if (!claim || !this.selectedFile) return;
        this.clearMessages();
        this.claimService.uploadDocument(claim.id, this.selectedFile).subscribe({
            next: doc => {
                this.infoMsg.set(`Piece jointe "${doc.fileName}" ajoutee au sinistre #${claim.id}.`);
                this.selectedFile = null;
                this.loadClaims();
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    takeUnderReview(): void {
        const claim = this.selectedClaim();
        if (!claim) return;
        this.clearMessages();
        this.claimService.review(claim.id, this.reviewComment).subscribe({
            next: updated => {
                this.infoMsg.set(`Sinistre #${updated.id} passe en UNDER_REVIEW.`);
                this.selectedClaim.set(updated);
                this.loadClaims();
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    decideClaim(decision: 'APPROVED' | 'REJECTED'): void {
        const claim = this.selectedClaim();
        if (!claim) return;
        if (decision === 'REJECTED' && !this.decisionReason.trim()) {
            this.errorMsg.set('Un motif est obligatoire pour rejeter un sinistre.');
            return;
        }
        this.clearMessages();
        this.claimService.decide(claim.id, { decision, reason: this.decisionReason }).subscribe({
            next: updated => {
                const evt = decision === 'APPROVED' ? 'claim.approved' : 'claim.rejected';
                this.infoMsg.set(`Sinistre #${updated.id} -> ${updated.status} (evenement RabbitMQ ${evt} publie).`);
                this.decisionReason = '';
                this.selectedClaim.set(updated);
                this.loadClaims();
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    statusClass(status: ClaimStatus): string {
        switch (status) {
            case 'PENDING': return 'badge-pending';
            case 'UNDER_REVIEW': return 'badge-review';
            case 'APPROVED': return 'badge-approved';
            case 'REJECTED': return 'badge-rejected';
            case 'PAID': return 'badge-paid';
        }
    }

    private clearMessages(): void {
        this.errorMsg.set(null);
        this.infoMsg.set(null);
    }

    private extractError(err: unknown): string {
        const e = err as { status?: number; error?: { message?: string; detail?: string }; message?: string };
        const status = e?.status ? `[HTTP ${e.status}] ` : '';
        const detail = e?.error?.message || e?.error?.detail || (typeof e?.error === 'string' ? e.error : '') || e?.message;
        return `${status}${detail || 'Erreur reseau ou serveur indisponible'}`;
    }
}