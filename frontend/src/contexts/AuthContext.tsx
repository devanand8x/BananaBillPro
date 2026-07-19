import React, { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import { useToast } from '@/hooks/use-toast';
import apiClient, { clearTokens } from '@/services/apiClient';
import { AxiosError } from 'axios';

// Helper to extract error message from axios errors
const getErrorMessage = (error: unknown, fallback: string): string => {
  if (error instanceof AxiosError) {
    return error.response?.data?.message ?? fallback;
  }
  if (error instanceof Error) {
    return error.message;
  }
  return fallback;
};

interface User {
  id: string;
  name: string;
  mobileNumber: string;
  roles: string[];
}

interface AuthContextType {
  user: User | null;
  loading: boolean;
  signIn: (mobile: string, password: string) => Promise<{ error: Error | null }>;
  signOut: () => Promise<void>;
  signOutAll: () => Promise<void>;
  sendOtp: (mobile: string) => Promise<{ error: Error | null }>;
  verifyOtp: (mobile: string, token: string) => Promise<{ error: Error | null }>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

// ── Session cache helpers ──────────────────────────────────────────────────
// JWT access token is in httpOnly cookie (XSS-proof, set by backend).
// User profile (name/mobile/roles) is cached in sessionStorage — NOT localStorage —
// so it auto-clears on browser close, never persists across sessions,
// and reduces XSS exposure surface. An XSS attack still can't steal the auth token.
const SESSION_KEY = 'bb_user_profile';

const readSessionUser = (): User | null => {
  try {
    const cached = sessionStorage.getItem(SESSION_KEY);
    return cached ? (JSON.parse(cached) as User) : null;
  } catch {
    return null;
  }
};

const writeSessionUser = (u: User) => {
  try { sessionStorage.setItem(SESSION_KEY, JSON.stringify(u)); } catch { /* ignore */ }
};

const clearSessionUser = () => {
  try { sessionStorage.removeItem(SESSION_KEY); } catch { /* ignore */ }
};

/**
 * Authentication Provider
 * Manages user authentication state with JWT access and refresh tokens.
 * Token lives in httpOnly cookie; user profile in sessionStorage for UX.
 */
export const AuthProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  // Instant init from sessionStorage cache (no spinner flash on page refresh)
  const [user, setUser] = useState<User | null>(readSessionUser);
  // Only show loading if we have NO cached user at all
  const [loading, setLoading] = useState(() => readSessionUser() === null);
  const { toast } = useToast();

  useEffect(() => {
    const verifySession = async () => {
      try {
        const response = await apiClient.get('/auth/me');
        const data = response.data.data;

        const userData: User = {
          id: data.id,
          name: data.name,
          mobileNumber: data.mobileNumber,
          roles: data.roles || []
        };

        setUser(userData);
        writeSessionUser(userData);
      } catch (error) {
        // Only clear user on explicit auth failure (401/403)
        // Keep cached user for transient errors (network, server starting, etc.)
        const status = (error as { response?: { status?: number } })?.response?.status;
        if (status === 401 || status === 403) {
          setUser(null);
          clearSessionUser();
        }
        // For other errors (network, timeout, 500), keep the cached user
      } finally {
        setLoading(false);
      }
    };

    verifySession();
  }, []);

  /**
   * Sign in with mobile and password
   * Tokens are set via HttpOnly cookies by the backend — not stored client-side
   */
  const signIn = async (mobile: string, password: string) => {
    try {
      const response = await apiClient.post('/auth/login', { mobile, password });
      const data = response.data.data || response.data;

      const userData: User = {
        id: data.user.id,
        name: data.user.name,
        mobileNumber: data.user.mobileNumber,
        roles: data.user.roles || []
      };
      writeSessionUser(userData);
      setUser(userData);

      toast({ title: 'Login successful!' });
      return { error: null };
    } catch (error: unknown) {
      const message = getErrorMessage(error, 'Login failed');
      toast({ title: 'Login failed', description: message, variant: 'destructive' });
      return { error: new Error(message) };
    }
  };

  /**
   * Sign out - revoke current session
   */
  const signOut = async () => {
    try {
      await apiClient.post('/auth/logout');
    } catch {
      console.warn('Logout API call failed, clearing local state anyway');
    } finally {
      clearTokens();
      clearSessionUser();
      setUser(null);
      toast({ title: 'Logged out successfully' });
    }
  };

  /**
   * Sign out from all devices - revoke all sessions
   */
  const signOutAll = async () => {
    try {
      await apiClient.post('/auth/logout-all');
      toast({ title: 'Logged out from all devices' });
    } catch {
      console.warn('Logout all failed');
    } finally {
      clearTokens();
      clearSessionUser();
      setUser(null);
    }
  };

  /**
   * Send OTP to mobile number
   */
  const sendOtp = async (mobile: string) => {
    try {
      await apiClient.post('/auth/send-otp', { mobile });
      toast({ title: 'OTP Sent!', description: 'Check your phone for the OTP' });
      return { error: null };
    } catch (error: unknown) {
      const message = getErrorMessage(error, 'Failed to send OTP');
      toast({ title: 'Error', description: message, variant: 'destructive' });
      return { error: new Error(message) };
    }
  };

  /**
   * Verify OTP and login
   */
  const verifyOtp = async (mobile: string, token: string) => {
    try {
      const response = await apiClient.post('/auth/verify-otp', { mobile, otp: token });
      const data = response.data.data || response.data;

      const userData: User = {
        id: data.user.id,
        name: data.user.name,
        mobileNumber: data.user.mobileNumber,
        roles: data.user.roles || []
      };
      writeSessionUser(userData);
      setUser(userData);

      toast({ title: 'OTP verified successfully!' });
      return { error: null };
    } catch (error: unknown) {
      const message = getErrorMessage(error, 'OTP verification failed');
      toast({ title: 'Verification failed', description: message, variant: 'destructive' });
      return { error: new Error(message) };
    }
  };

  return (
    <AuthContext.Provider value={{
      user,
      loading,
      signIn,
      signOut,
      signOutAll,
      sendOtp,
      verifyOtp,
    }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
