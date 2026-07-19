import { useEffect } from 'react';
import { Toaster } from "@/components/ui/toaster";
import { Toaster as Sonner } from "@/components/ui/sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Routes, Route, Navigate, useLocation } from "react-router-dom";
import { AuthProvider, useAuth } from "@/contexts/AuthContext";
import { LanguageProvider } from "@/contexts/LanguageContext";
import ErrorBoundary from "@/components/ErrorBoundary";
import { CACHE_TIME } from "@/lib/constants";

// ============================================================
// EAGER LOADED PAGES - For instantaneous page transitions
// ============================================================

import LoginPage from "./pages/LoginPage";
import ForgotPassword from "./pages/ForgotPassword";
import ResetPassword from "./pages/ResetPassword";
import OtpLogin from "./pages/OtpLogin";
import Dashboard from "./pages/Dashboard";
import CreateBill from "./pages/CreateBill";
import BillPreview from "./pages/BillPreview";
import BillHistory from "./pages/BillHistory";
import EditBill from "./pages/EditBill";
import Reports from "./pages/Reports";
import FarmerReport from "./pages/FarmerReport";
import StatementPreview from "./pages/StatementPreview";
import AdminPanel from "./pages/AdminPanel";
import NotFound from "./pages/NotFound";

// ============================================================
// QUERY CLIENT - Configured for optimal caching
// ============================================================
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: CACHE_TIME.MEDIUM,
      gcTime: CACHE_TIME.LONG,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

// ============================================================
// LOADING FALLBACK - Shown while lazy components load
// ============================================================
const PageLoader = () => (
  <div className="min-h-screen flex items-center justify-center bg-background">
    <div className="flex flex-col items-center gap-3">
      <div className="animate-spin rounded-full h-10 w-10 border-b-2 border-primary"></div>
      <p className="text-sm text-muted-foreground">Loading...</p>
    </div>
  </div>
);

// ============================================================
// SCROLL TO TOP - Automatically scroll to top on route change
// ============================================================
const ScrollToTop = () => {
  const { pathname } = useLocation();

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);

  return null;
};

// ============================================================
// ROUTE GUARDS
// ============================================================
const ProtectedRoute = ({ children }: { children: React.ReactNode }) => {
  const { user, loading } = useAuth();

  if (loading) {
    return <PageLoader />;
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  return <>{children}</>;
};

const AdminRoute = ({ children }: { children: React.ReactNode }) => {
  const { user, loading } = useAuth();
  if (loading) return <PageLoader />;
  if (!user) return <Navigate to="/login" replace />;
  if (!user.roles?.includes('ADMIN')) return <Navigate to="/dashboard" replace />;
  return <>{children}</>;
};

const PublicRoute = ({ children }: { children: React.ReactNode }) => {
  const { user, loading } = useAuth();

  if (loading) {
    return <PageLoader />;
  }

  if (user) {
    return <Navigate to="/dashboard" replace />;
  }

  return <>{children}</>;
};

// ============================================================
// APP COMPONENT - With Error Boundaries
// ============================================================
const App = () => (
  <QueryClientProvider client={queryClient}>
    <LanguageProvider>
      <AuthProvider>
        <TooltipProvider>
          <Toaster />
          <Sonner />
          <ErrorBoundary>
            <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
              <ScrollToTop />
              <Routes>
                {/* Redirects */}
                <Route path="/" element={<Navigate to="/login" replace />} />

                {/* Public Routes (Auth) - Separate error boundary */}
                <Route path="/login" element={
                  <ErrorBoundary>
                    <PublicRoute><LoginPage /></PublicRoute>
                  </ErrorBoundary>
                } />
                <Route path="/register" element={<Navigate to="/login" replace />} />
                <Route path="/forgot-password" element={<PublicRoute><ForgotPassword /></PublicRoute>} />
                <Route path="/reset-password" element={<PublicRoute><ResetPassword /></PublicRoute>} />
                <Route path="/otp-login" element={<PublicRoute><OtpLogin /></PublicRoute>} />

                {/* Protected Routes (App) - Separate error boundary */}
                <Route path="/dashboard" element={
                  <ErrorBoundary>
                    <ProtectedRoute><Dashboard /></ProtectedRoute>
                  </ErrorBoundary>
                } />
                <Route path="/create-bill" element={
                  <ErrorBoundary>
                    <ProtectedRoute><CreateBill /></ProtectedRoute>
                  </ErrorBoundary>
                } />
                <Route path="/bill/:id" element={<ProtectedRoute><BillPreview /></ProtectedRoute>} />
                <Route path="/history" element={<ProtectedRoute><BillHistory /></ProtectedRoute>} />
                <Route path="/edit-bill/:id" element={<ProtectedRoute><EditBill /></ProtectedRoute>} />

                {/* Protected Routes (Reports) - Separate error boundary */}
                <Route path="/reports" element={
                  <ErrorBoundary>
                    <ProtectedRoute><Reports /></ProtectedRoute>
                  </ErrorBoundary>
                } />
                <Route path="/farmer-report" element={<ProtectedRoute><FarmerReport /></ProtectedRoute>} />
                <Route path="/statement" element={<ProtectedRoute><StatementPreview /></ProtectedRoute>} />

                <Route path="/admin" element={<AdminRoute><AdminPanel /></AdminRoute>} />

                {/* 404 */}
                <Route path="*" element={<NotFound />} />
              </Routes>
            </BrowserRouter>
          </ErrorBoundary>
        </TooltipProvider>
      </AuthProvider>
    </LanguageProvider>
  </QueryClientProvider>
);

export default App;
