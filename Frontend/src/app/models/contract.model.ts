export type InsuranceCode = 'AUTO' | 'HOME' | 'HEALTH' | 'TRAVEL' | 'LIFE';
export type SubscriptionStatus = 'SUBMITTED' | 'APPROVED' | 'REJECTED';
export type ContractStatus = 'DRAFT' | 'ACTIVE' | 'EXPIRED' | 'SUSPENDED';

export interface GuaranteeResponse {
    id: number;
    name: string;
    coverageLimit: number;
    deductible: number;
}

export interface InsuranceTypeResponse {
    id: number;
    code: InsuranceCode;
    name: string;
    description?: string;
    basePremium: number;
    guarantees: GuaranteeResponse[];
}

export interface SubscriptionCreateRequest {
    insuranceTypeId: number;
    requestedStart: string; // yyyy-MM-dd
}

export interface SubscriptionDecisionRequest {
    decision: 'APPROVED' | 'REJECTED';
    reason?: string;
}

export interface SubscriptionResponse {
    id: number;
    userId: string;
    insuranceTypeId: number;
    insuranceTypeName: string;
    requestedStart: string;
    status: SubscriptionStatus;
    decisionReason?: string | null;
    createdAt: string;
    contractId?: number | null;
}

export interface ContractResponse {
    id: number;
    userId: string;
    policyNumber: string;
    startDate: string;
    endDate: string;
    premium: number;
    status: ContractStatus;
    guarantees: GuaranteeResponse[];
}