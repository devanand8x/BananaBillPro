import axios, { AxiosError, AxiosResponse, InternalAxiosRequestConfig } from 'axios';
import { logger } from '@/utils/logger';

/**
 * API Client with automatic token refresh and retry logic
 * 
 * Token Strategy:
 * - Access Token: short-lived, delivered via HttpOnly cookie
 * - Refresh Token: long-lived, delivered via HttpOnly cookie
 * - Both tokens are managed entirely by the backend via Set-Cookie headers
 * 
 * Retry Strategy:
 * - Retries on network errors and 5xx responses
 * - Exponential backoff: 1s → 2s → 4s (max 3 retries)
 * - Does NOT retry 4xx errors (client errors)
 */

// ============================================================
// CONFIGURATION
// ============================================================

/** Retry configuration */
const RETRY_CONFIG = {
    maxRetries: 3,
    baseDelay: 1000,       // 1 second
    maxDelay: 10000,       // 10 seconds
    retryableStatuses: [500, 502, 503, 504],
} as const;

// Determine API URL based on environment
const getApiUrl = () => {
    // Use environment variable if available
    if (import.meta.env.VITE_API_URL) {
        return import.meta.env.VITE_API_URL;
    }

    // Development fallback: gateway on port 8080
    if (import.meta.env.DEV) {
        return 'http://localhost:8080';
    }

    // Production: VITE_API_URL must be set (via .env.production or build args)
    throw new Error(
        '[API Client] VITE_API_URL is not set. ' +
        'Production builds require a valid VITE_API_URL environment variable.'
    );
};

// ============================================================
// AXIOS INSTANCE
// ============================================================

const apiUrl = getApiUrl();

const apiClient = axios.create({
    baseURL: apiUrl,
    timeout: 15000,
    withCredentials: true, // Crucial for sending/receiving HttpOnly cookies
    xsrfCookieName: 'XSRF-TOKEN', // Built-in support for Spring's CSRF cookie
    xsrfHeaderName: 'X-XSRF-TOKEN',
    headers: {
        'Content-Type': 'application/json',
    },
});

// ============================================================
// TOKEN MANAGEMENT
// ============================================================



// Flag to prevent multiple refresh attempts
let isRefreshing = false;
let failedQueue: Array<{
    resolve: (token: string) => void;
    reject: (error: Error) => void;
}> = [];

// Process queued requests after token refresh
const processQueue = (error: Error | null, token: string | null = null) => {
    failedQueue.forEach(promise => {
        if (error) {
            promise.reject(error);
        } else {
            promise.resolve(token!);
        }
    });
    failedQueue = [];
};

// ============================================================
// ERROR UTILITIES
// ============================================================

/** Structured API error with status, message, and optional field errors */
export class ApiError extends Error {
    public readonly status: number;
    public readonly data: unknown;
    public readonly errors?: Record<string, string>;

    constructor(status: number, message: string, data?: unknown, errors?: Record<string, string>) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.data = data;
        this.errors = errors;
    }

    /** Check if this is a client error (4xx) */
    get isClientError(): boolean {
        return this.status >= 400 && this.status < 500;
    }

    /** Check if this is a server error (5xx) */
    get isServerError(): boolean {
        return this.status >= 500;
    }
}

/**
 * Extract a human-readable error message from any error
 */
export function extractErrorMessage(error: unknown, fallback = 'An unexpected error occurred'): string {
    if (error instanceof ApiError) {
        return error.message;
    }
    if (error instanceof AxiosError) {
        const responseMessage = error.response?.data?.message;
        if (typeof responseMessage === 'string') return responseMessage;
        if (error.message) return error.message;
    }
    if (error instanceof Error) {
        return error.message;
    }
    return fallback;
}

// ============================================================
// RETRY LOGIC — Exponential backoff for network/server errors
// ============================================================

/** Calculate delay with exponential backoff + jitter */
function getRetryDelay(attempt: number): number {
    const delay = Math.min(
        RETRY_CONFIG.baseDelay * Math.pow(2, attempt),
        RETRY_CONFIG.maxDelay,
    );
    // Add ±25% jitter to prevent thundering herd
    const jitter = delay * 0.25 * (Math.random() * 2 - 1);
    return Math.round(delay + jitter);
}

/** Check if an error is retryable */
function isRetryable(error: AxiosError): boolean {
    // Network errors (no response) are retryable
    if (!error.response) return true;

    // Only retry server errors (5xx)
    return (RETRY_CONFIG.retryableStatuses as readonly number[]).includes(error.response.status);
}

/** Sleep utility */
const sleep = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));

// ============================================================
// INTERCEPTORS
// ============================================================

// Request interceptor - removed manual Authorization header as it's now handled by HttpOnly cookies
apiClient.interceptors.request.use(
    (config: InternalAxiosRequestConfig) => {
        // No longer reading from localStorage for web-based security
        return config;
    },
    (error) => Promise.reject(error)
);

// Response interceptor - handle 401 refresh, retry, and error transformation
apiClient.interceptors.response.use(
    (response: AxiosResponse) => response,
    async (error: AxiosError) => {
        const originalRequest = error.config as InternalAxiosRequestConfig & {
            _retry?: boolean;
            _retryCount?: number;
        };

        // --- Retry logic for network/server errors ---
        if (isRetryable(error) && !originalRequest._retry) {
            const retryCount = originalRequest._retryCount ?? 0;

            if (retryCount < RETRY_CONFIG.maxRetries) {
                originalRequest._retryCount = retryCount + 1;
                const delay = getRetryDelay(retryCount);

                logger.warn(
                    `[API] Retry ${retryCount + 1}/${RETRY_CONFIG.maxRetries} ` +
                    `for ${originalRequest.url} (delay: ${delay}ms)`
                );

                await sleep(delay);
                return apiClient(originalRequest);
            }
        }

        // --- Token refresh for 401 errors ---
        if (error.response?.status === 401 && !originalRequest._retry) {
            // Skip refresh for auth endpoints
            if (originalRequest.url?.includes('/auth/login') ||
                originalRequest.url?.includes('/auth/register') ||
                originalRequest.url?.includes('/auth/refresh')) {
                return Promise.reject(error);
            }

            // If already refreshing, queue this request
            if (isRefreshing) {
                return new Promise((resolve, reject) => {
                    failedQueue.push({ resolve, reject });
                }).then(() => {
                    return apiClient(originalRequest);
                });
            }

            originalRequest._retry = true;
            isRefreshing = true;

            try {
                // Refresh endpoint now identifies user via the refreshToken cookie
                await axios.post(`${getApiUrl()}/auth/refresh`, {}, { withCredentials: true });

                // If refresh success, replays the original failed request
                processQueue(null, null);
                return apiClient(originalRequest);

            } catch (refreshError) {
                processQueue(refreshError as Error, null);
                handleLogout();
                return Promise.reject(refreshError);
            } finally {
                isRefreshing = false;
            }
        }

        return Promise.reject(error);
    }
);

// ============================================================
// LOGOUT
// ============================================================

const handleLogout = () => {
    sessionStorage.removeItem('bb_user_profile');

    if (!window.location.pathname.includes('/login')) {
        window.location.href = '/login';
    }
};

// ============================================================
// TOKEN HELPERS
// ============================================================

export const setTokens = (_accessToken: string, _refreshToken: string) => {
    // Tokens are now set via Set-Cookie headers from the backend
};

export const clearTokens = () => {
    // Backend /auth/logout will clear cookies
};

export const getAccessToken = () => null; // Tokens are HttpOnly and inaccessible
export const getRefreshToken = () => null; // Tokens are HttpOnly and inaccessible

export default apiClient;
