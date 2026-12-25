import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
    ContractResponse,
    ContractStatus,
    InsuranceTypeResponse,
    SubscriptionCreateRequest,
    SubscriptionDecisionRequest,
    SubscriptionResponse,
    SubscriptionStatus
} from '../models/contract.model';
import { AuthService } from './auth.service';

export type ContractApiTarget = '' | 'http://localhost:8086' | 'http://localhost:8082';

@Injectable({ providedIn: 'root' })
export class ContractService {
    private readonly http = inject(HttpClient);
    private readonly auth = inject(AuthService);

    /** '' = proxy Angular (/api -> Gateway 8086) */
    readonly apiTarget = signal<ContractApiTarget>('');

    private get api(): string {
        return `${this.apiTarget()}/api`;
    }

    /** Jeton Keycloak envoye a contract-service (Authorization: Bearer ...) */
    private authHeaders(): HttpHeaders {
        const token = this.auth.token();
        return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders();
    }

    // ---------- public ----------
    hello(): Observable<string> {
        return this.http.get(`${this.api}/contracts/hello`, { responseType: 'text' });
    }

    getCatalogue(): Observable<InsuranceTypeResponse[]> {
        return this.http.get<InsuranceTypeResponse[]>(`${this.api}/insurance-types`);
    }

    // ---------- souscriptions ----------
    subscribe(req: SubscriptionCreateRequest): Observable<SubscriptionResponse> {
        return this.http.post<SubscriptionResponse>(`${this.api}/subscriptions`, req, { headers: this.authHeaders() });
    }

    mySubscriptions(): Observable<SubscriptionResponse[]> {
        return this.http.get<SubscriptionResponse[]>(`${this.api}/subscriptions/me`, { headers: this.authHeaders() });
    }

    subscriptionsByStatus(status?: SubscriptionStatus): Observable<SubscriptionResponse[]> {
        let params = new HttpParams();
        if (status) params = params.set('status', status);
        return this.http.get<SubscriptionResponse[]>(`${this.api}/subscriptions`, { headers: this.authHeaders(), params });
    }

    decide(id: number, req: SubscriptionDecisionRequest): Observable<SubscriptionResponse> {
        return this.http.patch<SubscriptionResponse>(`${this.api}/subscriptions/${id}/decision`, req, {
            headers: this.authHeaders()
        });
    }

    deleteSubscription(id: number): Observable<void> {
        return this.http.delete<void>(`${this.api}/subscriptions/${id}`, { headers: this.authHeaders() });
    }

    // ---------- contrats ----------
    myContracts(userId: string): Observable<ContractResponse[]> {
        return this.http.get<ContractResponse[]>(`${this.api}/contracts/client/${userId}`, { headers: this.authHeaders() });
    }

    allContracts(status?: ContractStatus): Observable<ContractResponse[]> {
        let params = new HttpParams();
        if (status) params = params.set('status', status);
        return this.http.get<ContractResponse[]>(`${this.api}/contracts`, { headers: this.authHeaders(), params });
    }

    updateContractStatus(id: number, status: ContractStatus): Observable<ContractResponse> {
        return this.http.patch<ContractResponse>(`${this.api}/contracts/${id}/status`, { status }, {
            headers: this.authHeaders()
        });
    }
}