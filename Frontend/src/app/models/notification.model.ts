export type NotificationChannel = 'EMAIL' | 'IN_APP';

export interface NotificationCreate {
    userId: string;
    type: string;
    title: string;
    message: string;
    channel: NotificationChannel;
}

export interface NotificationItem extends NotificationCreate {
    id: number;
    read: boolean;
    createdAt: string;
}

export interface UnreadCount {
    unread: number;
}
