import apiClient from './apiClient';
import type { SystemSettings } from '@/types';

// Re-export for existing consumers
export type { SystemSettings };

export const settingsService = {
    getSettings: async (): Promise<SystemSettings> => {
        const response = await apiClient.get('/admin/settings');
        return response.data.data || response.data;
    },

    updateSettings: async (settings: SystemSettings): Promise<SystemSettings> => {
        const response = await apiClient.put('/admin/settings', settings);
        return response.data.data || response.data;
    }
};
