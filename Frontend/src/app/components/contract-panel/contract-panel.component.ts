import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { ContractApiTarget, ContractService } from '../../services/contract.service';
import { ToastService } from '../../services/toast.service';
import {
    ContractResponse,
    ContractStatus,
    InsuranceTypeResponse,
    SubscriptionResponse,
    SubscriptionStatus
} from '../../models/contract.model';

@Component({
    selector: 'app-contract-panel',
    standalone: true,
    imports: [CommonModule, FormsModule],
    templateUrl: './contract-panel.component.html',
    styleUrl: './contract-panel.component.css'
})
export class ContractPanelComponent implements OnInit {
    readonly auth = inject(AuthService);
    private readonly contractService = inject(ContractService);
    private readonly toast = inject(ToastService);

    readonly helloMessage = signal<string>('Chargement...');
    readonly catalogue = signal<InsuranceTypeResponse[]>([]);
    readonly subscriptions = signal<SubscriptionResponse[]>([]);
    readonly contracts = signal<ContractResponse[]>([]);
    readonly selectedType = signal<InsuranceTypeResponse | null>(null);
    readonly loading = signal<boolean>(false);
    readonly errorMsg = signal<string | null>(null);
    readonly infoMsg = signal<string | null>(null);

    readonly apiTarget = this.contractService.apiTarget;
    readonly contractStatuses: ContractStatus[] = ['DRAFT', 'ACTIVE', 'SUSPENDED', 'EXPIRED'];

    /** Tableau de bord : compteurs recalcules a chaque changement des listes */
    readonly pendingCount = computed(() => this.subscriptions().filter(s => s.status === 'SUBMITTED').length);
    readonly activeCount = computed(() => this.contracts().filter(c => c.status === 'ACTIVE').length);
    readonly annualPremium = computed(() => this.contracts()
        .filter(c => c.status === 'ACTIVE')
        .reduce((sum, c) => sum + Number(c.premium ?? 0), 0));

    // formulaire client
    requestedStart = new Date().toISOString().slice(0, 10);
    // filtre agent
    statusFilter: SubscriptionStatus | '' = 'SUBMITTED';
    decisionReason = '';

    ngOnInit(): void {
        this.refreshAll();
    }

    onApiTargetChange(target: ContractApiTarget): void {
        this.contractService.apiTarget.set(target);
        this.refreshAll();
    }

    refreshAll(): void {
        this.clearMessages();
        this.loadHello();
        this.loadCatalogue();
        this.loadDataForRole();
    }

    loadHello(): void {
        this.contractService.hello().subscribe({
            next: msg => this.helloMessage.set(msg),
            error: err => this.helloMessage.set(`Indisponible (${this.extractError(err)})`)
        });
    }

    loadCatalogue(): void {
        this.contractService.getCatalogue().subscribe({
            next: list => {
                this.catalogue.set(list);
                if (list.length > 0 && !this.selectedType()) this.selectedType.set(list[0]);
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    /** CLIENT : ses souscriptions et ses contrats. AGENT / ADMIN : toutes les souscriptions et tous les contrats. */
    loadDataForRole(): void {
        const user = this.auth.user();
        if (!user) return;
        this.loading.set(true);

        if (this.auth.isStaff()) {
            this.contractService.subscriptionsByStatus(this.statusFilter || undefined).subscribe({
                next: list => { this.subscriptions.set(list); this.loading.set(false); },
                error: err => { this.loading.set(false); this.errorMsg.set(this.extractError(err)); }
            });
            this.contractService.allContracts().subscribe({
                next: list => this.contracts.set(list),
                error: err => this.errorMsg.set(this.extractError(err))
            });
        } else {
            this.contractService.mySubscriptions().subscribe({
                next: list => { this.subscriptions.set(list); this.loading.set(false); },
                error: err => { this.loading.set(false); this.errorMsg.set(this.extractError(err)); }
            });
            this.contractService.myContracts(user.sub).subscribe({
                next: list => this.contracts.set(list),
                error: err => this.errorMsg.set(this.extractError(err))
            });
        }
    }

    selectType(t: InsuranceTypeResponse): void {
        this.selectedType.set(t);
    }

    // ---------- CLIENT ----------
    subscribe(): void {
        const type = this.selectedType();
        if (!type) return;
        this.clearMessages();
        this.loading.set(true);
        this.contractService.subscribe({ insuranceTypeId: type.id, requestedStart: this.requestedStart }).subscribe({
            next: s => {
                this.loading.set(false);
                this.toast.success(`Demande #${s.id} (${s.insuranceTypeName}) envoyée : statut ${s.status}.`);
                this.loadDataForRole();
            },
            error: err => { this.loading.set(false); this.toast.error(this.extractError(err)); }
        });
    }

    cancel(s: SubscriptionResponse): void {
        this.clearMessages();
        this.contractService.deleteSubscription(s.id).subscribe({
            next: () => { this.toast.info(`Demande #${s.id} annulée.`); this.loadDataForRole(); },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    // ---------- AGENT / ADMIN ----------
    decide(s: SubscriptionResponse, decision: 'APPROVED' | 'REJECTED'): void {
        this.clearMessages();
        this.contractService.decide(s.id, { decision, reason: this.decisionReason || undefined }).subscribe({
            next: res => {
                const contrat = res.contractId ? ` -> contrat #${res.contractId} cree` : '';
                this.toast.success(`Demande #${res.id} : ${res.status}${contrat}.`);
                this.decisionReason = '';
                this.loadDataForRole();
            },
            error: err => this.toast.error(this.extractError(err))
        });
    }

    changeContractStatus(c: ContractResponse, status: ContractStatus): void {
        if (status === c.status) return;
        this.clearMessages();
        this.contractService.updateContractStatus(c.id, status).subscribe({
            next: res => { this.toast.success(`Contrat ${res.policyNumber} : ${res.status}.`); this.loadDataForRole(); },
            error: err => { this.toast.error(this.extractError(err)); this.loadDataForRole(); }
        });
    }

    /** Monogramme du type d'assurance (affiche dans un sceau) */
    typeIcon(code?: string): string {
        switch (code) {
            case 'AUTO': return 'Au';
            case 'HOME': return 'Ha';
            case 'HEALTH': return 'Sa';
            case 'TRAVEL': return 'Vo';
            case 'LIFE': return 'Vi';
            default: return 'As';
        }
    }

    /** Monogramme d'une demande a partir du nom de son type (la reponse ne contient pas le code) */
    iconForName(name?: string): string {
        const type = this.catalogue().find(t => t.name === name);
        return this.typeIcon(type?.code);
    }

    /** Libelle lisible d'un statut */
    statusLabel(status: string): string {
        switch (status) {
            case 'SUBMITTED': return 'En attente';
            case 'APPROVED': return 'Acceptée';
            case 'REJECTED': return 'Refusée';
            case 'DRAFT': return 'Brouillon';
            case 'ACTIVE': return 'En vigueur';
            case 'SUSPENDED': return 'Suspendu';
            case 'EXPIRED': return 'Expiré';
            default: return status;
        }
    }

    badgeClass(status: string): string {
        switch (status) {
            case 'SUBMITTED': case 'DRAFT': return 'badge-pending';
            case 'APPROVED': case 'ACTIVE': return 'badge-approved';
            case 'REJECTED': case 'SUSPENDED': return 'badge-rejected';
            default: return 'badge-review';
        }
    }

    private clearMessages(): void {
        this.errorMsg.set(null);
        this.infoMsg.set(null);
    }

    /** contract-service renvoie des ProblemDetail ({ detail, title }) ou { message } pour 401/403 */
    private extractError(err: unknown): string {
        const e = err as { status?: number; error?: { detail?: string; message?: string; title?: string }; message?: string };
        const status = e?.status ? `[HTTP ${e.status}] ` : '';
        const detail = e?.error?.detail || e?.error?.message || e?.error?.title
            || (typeof e?.error === 'string' ? e.error : '') || e?.message;
        return `${status}${detail || 'Erreur reseau ou contract-service indisponible'}`;
    }
}