export type ClaimStatus = 'PENDING' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'PAID';

export interface DocumentResponse {
  id: number;
  fileName: string;
  fileUrl: string;
  uploadedAt: string;
}

export interface ClaimResponse {
  id: number;
  userId: string;
  contractId: number;
  incidentDate: string;
  description: string;
  incidentLocation: string | null;
  estimatedDamage: number;
  status: ClaimStatus;
  decisionReason: string | null;
  createdAt: string;
  documents: DocumentResponse[];
}

export interface ClaimRequest {
  contractId: number;
  incidentDate: string;
  description: string;
  incidentLocation?: string;
  estimatedDamage: number;
}

export interface HistoryResponse {
  id: number;
  oldStatus: ClaimStatus | null;
  newStatus: ClaimStatus;
  changedBy: string;
  changedAt: string;
  comment: string;
}

export interface DecisionRequest {
  decision: 'APPROVED' | 'REJECTED';
  reason?: string;
}

export interface AuthUser {
  sub: string;
  username: string;
  email?: string;
  roles: string[];
  primaryRole: 'ADMIN' | 'AGENT' | 'CLIENT';
  exp?: number;
}
