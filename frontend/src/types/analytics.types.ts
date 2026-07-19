export interface RevenueTrendDTO {
    date: string;
    totalAmount: number;
    weight: number;
    billCount: number;
}

export interface FarmerRankingDTO {
    farmerId: string;
    farmerName: string;
    totalAmount: number;
    totalWeight: number;
    billCount: number;
    rank: number;
}

export interface PaymentAgingDTO {
    daysRange: string;
    totalAmount: number;
    billCount: number;
}
