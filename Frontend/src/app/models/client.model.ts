export type ClientStatus = 'ACTIVE' | 'INACTIVE';
export type NotificationChannel = 'EMAIL' | 'IN_APP';

export interface AddressDto {
    street?: string;
    city?: string;
    postalCode?: string;
    country?: string;
}

export interface PreferencesDto {
    notificationChannel?: NotificationChannel;
    language?: string;
}

export interface ClientRequest {
    keycloakUserId: string;
    firstName: string;
    lastName: string;
    email: string;
    phone?: string;
    birthDate?: string;
    address?: AddressDto;
    preferences?: PreferencesDto;
}

export interface ClientResponse {
    id: number;
    keycloakUserId: string;
    firstName: string;
    lastName: string;
    email: string;
    phone?: string;
    birthDate?: string;
    status: ClientStatus;
    createdAt?: string;
    address?: AddressDto;
    preferences?: PreferencesDto;
}

export interface PageResponse<T> {
    content: T[];
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
}