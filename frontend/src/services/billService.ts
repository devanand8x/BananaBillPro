import apiClient from './apiClient';
import { AxiosError } from 'axios';
import type { Farmer, Bill, BackendBillResponse, CreateBillInput } from '@/types';

// Re-export types so existing consumers don't break
export type { Farmer, Bill, CreateBillInput, BackendBillResponse };
export type { BillWithFarmer } from '@/types';

// ========== FARMER SERVICE ==========
export const farmerService = {
  async findByMobile(mobile: string): Promise<Farmer | null> {
    try {
      const response = await apiClient.get(`/farmers/mobile/${mobile}`);
      return response.data.data || response.data;
    } catch (error: unknown) {
      const axiosError = error as AxiosError;
      if (axiosError.response?.status === 404) return null;
      throw error;
    }
  },

  async upsert(farmer: { mobileNumber: string; name: string; address?: string }): Promise<Farmer> {
    const response = await apiClient.post('/farmers', farmer);
    return response.data.data || response.data;
  },

  async getAll(): Promise<Farmer[]> {
    const response = await apiClient.get('/farmers');
    return response.data.data || response.data;
  }
};

// Transform nested backend response to flat frontend structure
function transformBillResponse(backendBill: BackendBillResponse): Bill {
  // Handle both nested (from /bills/recent) and flat (from /bills/search-with-filters) structures
  const isNested = backendBill.weight && backendBill.payment;

  const farmer = backendBill.farmer ?? {};
  const weightBlock = isNested ? backendBill.weight : undefined;
  const paymentBlock = isNested ? backendBill.payment : undefined;

  return {
    id: backendBill.id,
    billNumber: backendBill.billNumber,
    farmerId: farmer.id ?? backendBill.farmerId ?? '',
    farmer: {
      id: farmer.id ?? '',
      name: farmer.name ?? '',
      mobile: farmer.mobile ?? farmer.mobileNumber ?? '',
      village: farmer.village ?? farmer.address ?? '',
    },
    vehicleNumber: backendBill.vehicleNumber,
    grossWeight: weightBlock?.grossWeight ?? backendBill.grossWeight ?? 0,
    pattiWeight: weightBlock?.pattiWeight ?? backendBill.pattiWeight ?? 0,
    boxCount: weightBlock?.boxCount ?? backendBill.boxCount ?? 0,
    netWeight: weightBlock?.netWeight ?? backendBill.netWeight ?? 0,
    dandaWeight: weightBlock?.dandaWeight ?? backendBill.dandaWeight ?? 0,
    tutWastage: weightBlock?.tutWastage ?? backendBill.tutWastage ?? 0,
    finalNetWeight: weightBlock?.finalNetWeight ?? backendBill.finalNetWeight ?? 0,
    ratePerKg: paymentBlock?.ratePerKg ?? backendBill.ratePerKg ?? 0,
    totalAmount: paymentBlock?.totalAmount ?? backendBill.totalAmount ?? 0,
    majuri: paymentBlock?.majuri ?? backendBill.majuri ?? 0,
    netAmount: paymentBlock?.netAmount ?? backendBill.netAmount ?? 0,
    paymentStatus: backendBill.paymentStatus ?? paymentBlock?.paymentStatus ?? 'UNPAID',
    paidAmount: paymentBlock?.paidAmount ?? backendBill.paidAmount ?? 0,
    advanceAmount: 0,
    createdAt: backendBill.createdAt,
    updatedAt: backendBill.updatedAt ?? backendBill.createdAt,
    dandaPercentage: backendBill.dandaPercentage ?? weightBlock?.dandaPercentage,
    boxWeightKg: backendBill.boxWeightKg ?? weightBlock?.boxWeightKg,
  };
}

// ========== BILL SERVICE ==========
export const billService = {
  async create(billData: CreateBillInput): Promise<Bill> {
    const response = await apiClient.post('/bills', billData);
    const backendBill = response.data.data || response.data;
    return transformBillResponse(backendBill);
  },

  async getById(id: string): Promise<Bill | null> {
    try {
      const response = await apiClient.get(`/bills/${id}`);
      const backendBill = response.data.data || response.data;
      return transformBillResponse(backendBill);
    } catch (error: unknown) {
      const axiosError = error as AxiosError;
      if (axiosError.response?.status === 404) return null;
      throw error;
    }
  },

  async getByBillNumber(billNumber: string): Promise<Bill | null> {
    try {
      const response = await apiClient.get(`/bills/number/${billNumber}`);
      const backendBill = response.data.data || response.data;
      return transformBillResponse(backendBill);
    } catch (error: unknown) {
      const axiosError = error as AxiosError;
      if (axiosError.response?.status === 404) return null;
      throw error;
    }
  },

  async getByFarmerMobile(mobile: string): Promise<Bill[]> {
    try {
      const response = await apiClient.get(`/bills/farmer/${mobile}?size=100`);
      const data = response.data.data || response.data;
      // Handle Spring Page object where list is in data.content
      const billsArray = Array.isArray(data) ? data : (data.content && Array.isArray(data.content)) ? data.content : [];
      return billsArray.map(transformBillResponse);
    } catch (error) {
      console.error('Error fetching bills by farmer mobile:', error);
      return [];
    }
  },

  async getTodayCount(): Promise<number> {
    const response = await apiClient.get('/bills/stats/today');
    const data = response.data.data || response.data;
    return data.count;
  },

  async getTotalCount(): Promise<number> {
    const response = await apiClient.get('/bills/stats/total');
    const data = response.data.data || response.data;
    return data.count;
  },

  async getRecent(limit = 10): Promise<Bill[]> {
    const response = await apiClient.get(`/bills/recent?limit=${limit}`);
    const backendBills = response.data.data || response.data;
    return backendBills.map(transformBillResponse);
  },

  async sendToWhatsApp(billId: string, imageUrl: string): Promise<{ message: string; phone: string }> {
    const response = await apiClient.post(`/bills/${billId}/send-whatsapp`, { imageUrl });
    return response.data.data || response.data;
  },

  async update(id: string, billData: CreateBillInput): Promise<Bill> {
    const response = await apiClient.put(`/bills/${id}`, billData);
    return response.data.data || response.data;
  },

  async delete(id: string): Promise<void> {
    await apiClient.delete(`/bills/${id}`);
  },

  async getByDateRange(startDate: string, endDate: string): Promise<{
    bills: Bill[];
    totalAmount: number;
    totalWeight: number;
  }> {
    const response = await apiClient.get('/bills/filter', {
      params: { startDate, endDate }
    });
    return response.data.data || response.data;
  },

  async searchWithFilters(filters: {
    mobile?: string;
    startDate?: string;
    endDate?: string;
    paymentStatus?: string;
  }): Promise<Bill[]> {
    const params = new URLSearchParams();
    if (filters.mobile) params.append('mobileNumber', filters.mobile);
    if (filters.startDate) params.append('startDate', filters.startDate);
    if (filters.endDate) params.append('endDate', filters.endDate);
    if (filters.paymentStatus) params.append('paymentStatus', filters.paymentStatus);
    params.append('size', '100');

    const queryString = params.toString();
    const url = `/bills/search-with-filters${queryString ? `?${queryString}` : ''}`;
    const response = await apiClient.get(url);
    const data = response.data.data || response.data;

    // Backend returns { bills: [...], count: N, ... }
    // We need just the bills array
    if (data.bills && Array.isArray(data.bills)) {
      return data.bills.map(transformBillResponse);
    }
    return Array.isArray(data) ? data.map(transformBillResponse) : [];
  },
};

// ========== REPORT SERVICE ==========
export const reportService = {
  async getMonthlyReport(year: number, month: number, page = 0, size = 100): Promise<{
    totalBills: number;
    totalAmount: number;
    totalWeight: number;
    averageAmount: number;
    farmers: Array<{ name: string; mobile: string; billCount: number; totalAmount: number; totalWeight: number }>;
    bills: Bill[];
    totalPages: number;
    totalElements: number;
    currentPage: number;
  }> {
    const response = await apiClient.get('/reports/monthly', {
      params: { year, month, page, size }
    });
    const data = response.data.data || response.data;
    return {
      ...data,
      bills: (data.bills || []).map(transformBillResponse)
    };
  },

  async getAvailableMonths(): Promise<Array<{ year: number; month: number; label: string }>> {
    const response = await apiClient.get('/reports/available-months');
    return response.data.data || response.data;
  },

  async sendStatementToWhatsApp(
    mobileNumber: string,
    farmerName: string,
    billCount: number,
    totalAmount: number,
    imageUrl: string
  ): Promise<{ success: boolean; message: string }> {
    const response = await apiClient.post('/reports/send-statement-whatsapp', null, {
      params: { mobileNumber, farmerName, billCount, totalAmount, imageUrl }
    });
    return response.data.data || response.data;
  },

  async getDateRangeReport(startDate: string, endDate: string, page = 0, size = 100): Promise<{
    bills: Bill[];
    totalAmount: number;
    totalWeight: number;
    totalPages: number;
    totalElements: number;
    currentPage: number;
  }> {
    const response = await apiClient.get('/reports/date-range', {
      params: { startDate, endDate, page, size }
    });
    const data = response.data.data || response.data;
    return {
      ...data,
      bills: (data.bills || []).map(transformBillResponse)
    };
  },
};

// ========== PAYMENT SERVICE ==========
export const paymentService = {
  async markAsPaid(billId: string): Promise<Bill> {
    const response = await apiClient.post(`/bills/${billId}/mark-paid`);
    return response.data.data || response.data;
  },

  async recordPayment(billId: string, amount: number): Promise<Bill> {
    const response = await apiClient.post(`/bills/${billId}/record-payment`, null, {
      params: { amount }
    });
    return response.data.data || response.data;
  },

  async getUnpaidBills(): Promise<Bill[]> {
    const response = await apiClient.get('/bills/unpaid');
    return response.data.data || response.data;
  },

  async getOverdueBills(): Promise<Bill[]> {
    const response = await apiClient.get('/bills/overdue');
    return response.data.data || response.data;
  },

  async getUnpaidStats(): Promise<{ count: number; totalAmount: number }> {
    const response = await apiClient.get('/bills/stats/unpaid');
    return response.data.data || response.data;
  },

  async setDueDate(billId: string, dueDate: string): Promise<Bill> {
    const response = await apiClient.post(`/bills/${billId}/set-due-date`, null, {
      params: { dueDate }
    });
    return response.data.data || response.data;
  },

  async sendPaymentConfirmation(billId: string): Promise<{ success: boolean; message: string }> {
    const response = await apiClient.post(`/bills/${billId}/send-confirmation`);
    return response.data.data || response.data;
  },
};

// ========== FARMER REPORT SERVICE ==========
export interface FarmerReportData {
  farmer: Farmer;
  bills: Bill[];
  totalBills: number;
  totalAmount: number;
  totalWeight: number;
  unpaidAmount: number;
  unpaidBills: number;
  isFiltered: boolean;
  totalBillsUnfiltered?: number;
}

export const farmerReportService = {
  async getFarmerReport(farmerId: string, filters?: {
    startDate?: string;
    endDate?: string;
    paymentStatus?: string;
    page?: number;
    size?: number;
  }): Promise<FarmerReportData> {
    const params = new URLSearchParams();
    if (filters?.startDate) params.append('startDate', filters.startDate);
    if (filters?.endDate) params.append('endDate', filters.endDate);
    if (filters?.paymentStatus && filters.paymentStatus !== 'ALL') params.append('paymentStatus', filters.paymentStatus);
    params.append('page', String(filters?.page ?? 0));
    params.append('size', String(filters?.size ?? 500));

    const queryString = params.toString();
    const url = `/bills/farmer-report/${farmerId}${queryString ? `?${queryString}` : ''}`;
    const response = await apiClient.get(url);
    const data = response.data.data || response.data;
    return {
      ...data,
      bills: (data.bills || []).map(transformBillResponse),
    };
  },
};
