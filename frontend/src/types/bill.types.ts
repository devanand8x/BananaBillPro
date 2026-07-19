/**
 * Bill Domain Types
 * Single source of truth for all bill-related interfaces
 */

import type { Farmer } from './index';

// ==================== Frontend Bill Model ====================

export type PaymentStatus = 'UNPAID' | 'PAID';

export interface Bill {
    id: string;
    billNumber: string;
    farmerId: string;
    farmer: {
        id: string;
        name: string;
        mobile: string;
        village?: string;
    };
    vehicleNumber?: string;

    // Weight calculations
    grossWeight: number;
    pattiWeight: number;
    boxCount: number;
    netWeight: number;
    dandaWeight: number;
    tutWastage: number;
    finalNetWeight: number;

    // Payment calculations
    ratePerKg: number;
    totalAmount: number;
    majuri: number;
    netAmount: number;

    // Payment status
    paymentStatus: PaymentStatus;
    paidAmount: number;
    advanceAmount: number;
    paymentDate?: string;
    dueDate?: string;

    // Settings snapshot
    dandaPercentage?: number;
    boxWeightKg?: number;

    // Audit
    createdBy?: string;
    createdAt: string;
    updatedAt: string;
}

export type BillWithFarmer = Bill;

// ==================== Bill Creation ====================

export interface CreateBillInput {
    farmerId: string;
    vehicleNumber?: string | null;
    grossWeight: number;
    pattiWeight: number;
    boxCount: number;
    tutWastage: number;
    ratePerKg: number;
    majuri: number;
    dandaPercentage?: number;
    boxWeightKg?: number;
}

// ==================== Backend Response (for transformation) ====================

export interface BackendBillResponse {
    id: string;
    billNumber: string;
    farmerId?: string;
    farmer?: {
        id?: string;
        name?: string;
        mobile?: string;
        mobileNumber?: string;
        village?: string;
        address?: string;
    };
    vehicleNumber?: string;

    // Weight — may be nested or flat
    weight?: {
        grossWeight?: number;
        pattiWeight?: number;
        boxCount?: number;
        netWeight?: number;
        dandaWeight?: number;
        tutWastage?: number;
        finalNetWeight?: number;
        dandaPercentage?: number;
        boxWeightKg?: number;
    };
    grossWeight?: number;
    pattiWeight?: number;
    boxCount?: number;
    netWeight?: number;
    dandaWeight?: number;
    tutWastage?: number;
    finalNetWeight?: number;

    // Payment — may be nested or flat
    payment?: {
        ratePerKg?: number;
        totalAmount?: number;
        majuri?: number;
        netAmount?: number;
        paymentStatus?: PaymentStatus;
        paidAmount?: number;
    };
    ratePerKg?: number;
    totalAmount?: number;
    majuri?: number;
    netAmount?: number;
    paymentStatus?: PaymentStatus;
    paidAmount?: number;

    dandaPercentage?: number;
    boxWeightKg?: number;
    createdAt: string;
    updatedAt?: string;
    createdBy?: string;
}

// ==================== Bill Filter / Search ====================

export interface BillFilterParams {
    mobile?: string;
    startDate?: string;
    endDate?: string;
    paymentStatus?: string;
}

// ==================== Payment History ====================

export interface PaymentHistory {
    id: string;
    billId: string;
    amount: number;
    paidAt: string;
    method?: string;
    note?: string;
}

// ==================== Report Types ====================

export interface FarmerSummary {
    name: string;
    mobile: string;
    billCount: number;
    totalAmount: number;
    totalWeight: number;
}

export interface MonthlyReport {
    totalBills: number;
    totalAmount: number;
    totalWeight: number;
    averageAmount: number;
    farmers: FarmerSummary[];
    bills: Bill[];
}

export interface DateRangeReport {
    bills: Bill[];
    totalAmount: number;
    totalWeight: number;
}
