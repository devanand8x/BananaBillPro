/**
 * API Layer Types
 * Shared response/error types used by apiClient and all services
 */

/** Standard backend API response wrapper */
export interface ApiResponse<T> {
    success: boolean;
    message?: string;
    data?: T;
}

/** Paginated response from backend */
export interface PaginatedResponse<T> {
    content: T[];
    totalElements: number;
    totalPages: number;
    page: number;
    size: number;
}

/** Retry configuration for API client */
export interface RetryConfig {
    /** Maximum number of retries (default: 3) */
    maxRetries: number;
    /** Base delay in ms before first retry (default: 1000) */
    baseDelay: number;
    /** Maximum delay in ms (default: 10000) */
    maxDelay: number;
    /** HTTP status codes that trigger a retry */
    retryableStatuses: number[];
}

/** Structured API error */
export interface ApiErrorData {
    status: number;
    message: string;
    errors?: Record<string, string>;
    timestamp?: string;
}
