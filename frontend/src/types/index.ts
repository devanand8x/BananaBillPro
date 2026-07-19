/**
 * Centralized Type Definitions
 * Re-exports all domain types from sub-modules
 */

// ==================== Core Domain Types ====================

// Farmer
export interface Farmer {
    id: string;
    name: string;
    mobileNumber: string;
    address?: string;
    createdBy?: string;
    createdAt?: string;
    updatedAt?: string;
}

// User
export interface User {
    id: string;
    name: string;
    mobileNumber: string;
    role: 'ADMIN' | 'TRADER';
    roles?: string[];
}

// Auth
export interface LoginRequest {
    mobileNumber: string;
    password: string;
}

export interface LoginResponse {
    accessToken: string;
    refreshToken: string;
    user: User;
}

// Dashboard
export interface DashboardStats {
    todayBillsCount: number;
    totalBillsCount: number;
    unpaidCount: number;
    totalUnpaidAmount: number;
}

// ==================== Re-exports from sub-modules ====================

export type {
    ApiResponse,
    PaginatedResponse,
    RetryConfig,
    ApiErrorData,
} from './api.types';

export type {
    Bill,
    BillWithFarmer,
    CreateBillInput,
    BackendBillResponse,
    BillFilterParams,
    PaymentHistory,
    PaymentStatus,
    FarmerSummary,
    MonthlyReport,
    DateRangeReport,
} from './bill.types';

export type {
    SystemSettings,
} from './settings.types';
