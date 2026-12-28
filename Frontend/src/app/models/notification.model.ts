export interface AppNotification {
    id: number;
    userId: string;
    type: string;
    title: string;
    message: string;
    channel: 'EMAIL' | 'IN_APP';
    read: boolean;
    createdAt: string;
}
