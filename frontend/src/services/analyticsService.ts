import apiClient from './apiClient';
import type { RevenueTrendDTO, FarmerRankingDTO, PaymentAgingDTO } from '@/types/analytics.types';

export const analyticsService = {
    /**
     * Get revenue trends (aggregated by month/day)
     */
    async getRevenueTrend(start: string, end: string, interval: 'day' | 'month' = 'month'): Promise<RevenueTrendDTO[]> {
        const response = await apiClient.get('/analytics/revenue-trend', {
            params: { start, end, interval }
        });
        return response.data.data || response.data;
    },

    /**
     * Get top performing farmers
     */
    async getTopFarmers(start: string, end: string, limit = 10): Promise<FarmerRankingDTO[]> {
        const response = await apiClient.get('/analytics/top-farmers', {
            params: { start, end, limit }
        });
        return response.data.data || response.data;
    },

    /**
     * Get payment aging analysis
     */
    async getPaymentAging(): Promise<PaymentAgingDTO[]> {
        const response = await apiClient.get('/analytics/payment-aging');
        return response.data.data || response.data;
    }
};
