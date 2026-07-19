/**
 * System Settings Types
 * Matches backend SystemSettings entity
 */

export interface SystemSettings {
    shopName: string;
    shopAddress: string;
    shopMobile: string;
    defaultMajuri: number;
    defaultTutWastage: number;
    dandaPercentage: number;
    boxWeightKg: number;
    billPrefix: string;
    whatsappTemplate: string;
}
