/**
 * Simple logger utility that wraps console methods.
 * In development, all levels are active.
 * In production, only warn and error are emitted.
 */

const isDev = import.meta.env.DEV;

export const logger = {
    debug: (...args: unknown[]) => {
        if (isDev) console.debug('[DEBUG]', ...args);
    },
    info: (...args: unknown[]) => {
        if (isDev) console.info('[INFO]', ...args);
    },
    warn: (...args: unknown[]) => {
        console.warn('[WARN]', ...args);
    },
    error: (...args: unknown[]) => {
        console.error('[ERROR]', ...args);
    },
} as const;
