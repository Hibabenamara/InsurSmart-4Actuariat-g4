import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { ClientApiTarget, ClientService } from '../../services/client.service';
import { ClientRequest, ClientResponse, ClientStatus } from '../../models/client.model';

@Component({
    selector: 'app-client-panel',
    standalone: true,
    imports: [CommonModule, FormsModule],
    templateUrl: './client-panel.component.html',
    styleUrl: '../../app.component.css'
})
export class ClientPanelComponent implements OnInit {
    readonly auth = inject(AuthService);
    private readonly clientService = inject(ClientService);

    readonly helloMessage = signal<string>('Chargement...');
    readonly clients = signal<ClientResponse[]>([]);
    readonly selectedClient = signal<ClientResponse | null>(null);
    readonly loading = signal<boolean>(false);
    readonly errorMsg = signal<string | null>(null);
    readonly infoMsg = signal<string | null>(null);

    searchQuery = '';
    isEditing = false;

    formModel: ClientRequest = this.emptyForm();
    readonly apiTarget = this.clientService.apiTarget;

    ngOnInit(): void {
        this.loadHello();
        this.loadDataForRole();
    }

    onApiTargetChange(target: ClientApiTarget): void {
        this.clientService.apiTarget.set(target);
        this.loadHello();
        this.loadDataForRole();
    }

    loadHello(): void {
        this.clientService.hello().subscribe({
            next: msg => this.helloMessage.set(msg),
            error: err => this.helloMessage.set(`Indisponible (${this.extractError(err)})`)
        });
    }

    loadDataForRole(): void {
        const user = this.auth.user();
        if (!user) return;

        this.loading.set(true);
        this.clearMessages();

        if (this.auth.isStaff()) {
            this.clientService.getAll().subscribe({
                next: list => {
                    this.clients.set(list);
                    this.loading.set(false);
                    if (list.length > 0 && !this.selectedClient()) {
                        this.selectClient(list[0]);
                    }
                },
                error: err => {
                    this.loading.set(false);
                    this.errorMsg.set(this.extractError(err));
                }
            });
        } else {
            this.clientService.getByKeycloakUserId(user.sub).subscribe({
                next: profile => {
                    this.loading.set(false);
                    this.clients.set([profile]);
                    this.selectClient(profile);
                },
                error: err => {
                    this.loading.set(false);
                    this.selectedClient.set(null);
                    this.prefillFromKeycloak();
                    this.infoMsg.set('Aucun profil client trouve pour votre compte Keycloak. Completez le formulaire ci-contre.');
                    if ((err as { status?: number })?.status !== 404) {
                        this.errorMsg.set(this.extractError(err));
                    }
                }
            });
        }
    }

    searchClients(): void {
        if (!this.searchQuery.trim()) {
            this.loadDataForRole();
            return;
        }
        this.loading.set(true);
        this.clientService.search(this.searchQuery.trim()).subscribe({
            next: page => {
                this.clients.set(page.content);
                this.loading.set(false);
            },
            error: err => {
                this.loading.set(false);
                this.errorMsg.set(this.extractError(err));
            }
        });
    }

    selectClient(client: ClientResponse): void {
        this.selectedClient.set(client);
        this.isEditing = false;
    }

    startCreate(): void {
        this.isEditing = false;
        this.selectedClient.set(null);
        this.prefillFromKeycloak();
    }

    startEdit(client: ClientResponse): void {
        this.isEditing = true;
        this.formModel = {
            keycloakUserId: client.keycloakUserId,
            firstName: client.firstName,
            lastName: client.lastName,
            email: client.email,
            phone: client.phone ?? '',
            birthDate: client.birthDate ?? '',
            address: {
                street: client.address?.street ?? '',
                city: client.address?.city ?? '',
                postalCode: client.address?.postalCode ?? '',
                country: client.address?.country ?? 'Tunisie'
            },
            preferences: {
                notificationChannel: client.preferences?.notificationChannel ?? 'EMAIL',
                language: client.preferences?.language ?? 'fr'
            }
        };
    }

    saveClient(): void {
        this.clearMessages();
        if (!this.formModel.firstName.trim() || !this.formModel.lastName.trim() || !this.formModel.email.trim()) {
            this.errorMsg.set('Prenom, nom et email sont obligatoires.');
            return;
        }
        this.loading.set(true);
        const current = this.selectedClient();

        const obs = this.isEditing && current
            ? this.clientService.update(current.id, this.formModel)
            : this.clientService.create(this.formModel);

        obs.subscribe({
            next: saved => {
                this.loading.set(false);
                this.isEditing = false;
                this.selectedClient.set(saved);
                this.infoMsg.set(`Client #${saved.id} (${saved.firstName} ${saved.lastName}) enregistre.`);
                this.loadDataForRole();
            },
            error: err => {
                this.loading.set(false);
                this.errorMsg.set(this.extractError(err));
            }
        });
    }

    toggleStatus(client: ClientResponse): void {
        const nextStatus: ClientStatus = client.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
        this.clearMessages();
        this.clientService.updateStatus(client.id, nextStatus).subscribe({
            next: updated => {
                this.infoMsg.set(`Statut du client #${updated.id} passe a ${updated.status}.`);
                this.selectedClient.set(updated);
                this.loadDataForRole();
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    deleteClient(client: ClientResponse): void {
        this.clearMessages();
        this.clientService.delete(client.id).subscribe({
            next: () => {
                this.infoMsg.set(`Client #${client.id} supprime.`);
                this.selectedClient.set(null);
                this.loadDataForRole();
            },
            error: err => this.errorMsg.set(this.extractError(err))
        });
    }

    private prefillFromKeycloak(): void {
        const u = this.auth.user();
        this.formModel = this.emptyForm();
        if (u && !this.auth.isStaff()) {
            this.formModel.keycloakUserId = u.sub;
            this.formModel.email = u.email ?? '';
        }
    }

    private emptyForm(): ClientRequest {
        return {
            keycloakUserId: '',
            firstName: '',
            lastName: '',
            email: '',
            phone: '',
            birthDate: '',
            address: { street: '', city: 'Sfax', postalCode: '', country: 'Tunisie' },
            preferences: { notificationChannel: 'EMAIL', language: 'fr' }
        };
    }

    private clearMessages(): void {
        this.errorMsg.set(null);
        this.infoMsg.set(null);
    }

    private extractError(err: unknown): string {
        const e = err as { status?: number; error?: { message?: string }; message?: string };
        const status = e?.status ? `[HTTP ${e.status}] ` : '';
        const detail = e?.error?.message || (typeof e?.error === 'string' ? e.error : '') || e?.message;
        return `${status}${detail || 'Erreur reseau ou client-service indisponible'}`;
    }
}