import apiClient from './apiClient';
import type { User } from '@/types';

// Re-export for existing consumers
export type { User };

export const adminService = {
    getUsers: async (): Promise<User[]> => {
        const response = await apiClient.get('/admin/users');
        const data = response.data.data || response.data;
        // Backend returns Page<UserDTO>
        return data.content || data;
    },

    createUser: async (userData: { name: string; mobileNumber: string; password: string }): Promise<User> => {
        const response = await apiClient.post('/admin/users', userData);
        return response.data.data || response.data;
    },

    updateUserRoles: async (userId: string, roles: string[]): Promise<User> => {
        const response = await apiClient.put(`/admin/users/${userId}/roles`, roles);
        return response.data.data || response.data;
    },

    deleteUser: async (userId: string): Promise<void> => {
        await apiClient.delete(`/admin/users/${userId}`);
    },
};
