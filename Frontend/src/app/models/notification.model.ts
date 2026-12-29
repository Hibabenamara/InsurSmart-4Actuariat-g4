export type NotificationChannel = 'EMAIL' | 'IN_APP';

export interface NotificationCreate {
    userId: string;
    type: string;
    title: string;
    message: string;
    channel: NotificationChannel;
}

export interface AppNotification extends NotificationCreate {
    id: number;
    read: boolean;
    createdAt: string;
}
