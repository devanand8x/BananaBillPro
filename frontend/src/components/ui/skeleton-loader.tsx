import React from 'react';

const Skeleton = ({ className = '' }: { className?: string }) => (
  <div className={`animate-pulse rounded-lg bg-muted/60 ${className}`} />
);

export const DashboardSkeleton = () => (
  <div className="min-h-screen bg-gradient-to-br from-background via-muted/20 to-background">
    <header className="header-bar">
      <div className="max-w-7xl mx-auto px-4 py-4 flex justify-between items-center">
        <div className="flex items-center gap-3">
          <Skeleton className="w-12 h-12 rounded-2xl" />
          <Skeleton className="w-28 h-6" />
        </div>
        <div className="flex items-center gap-3">
          <Skeleton className="w-8 h-8 rounded-full" />
          <Skeleton className="w-8 h-8 rounded-full" />
        </div>
      </div>
    </header>
    <main className="max-w-7xl mx-auto px-4 py-8">
      <div className="mb-8">
        <Skeleton className="w-64 h-9 mb-2" />
        <Skeleton className="w-48 h-5" />
      </div>
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
        <div className="bg-card rounded-2xl p-6 shadow-md border border-border/40">
          <div className="flex items-center gap-5">
            <Skeleton className="w-16 h-16 rounded-2xl" />
            <div>
              <Skeleton className="w-24 h-4 mb-2" />
              <Skeleton className="w-16 h-10" />
            </div>
          </div>
        </div>
        <div className="bg-card rounded-2xl p-6 shadow-md border border-border/40">
          <div className="flex items-center gap-5">
            <Skeleton className="w-16 h-16 rounded-2xl" />
            <div>
              <Skeleton className="w-24 h-4 mb-2" />
              <Skeleton className="w-16 h-10" />
            </div>
          </div>
        </div>
      </div>
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <Skeleton className="h-16 rounded-xl" />
        <Skeleton className="h-16 rounded-xl" />
        <Skeleton className="h-16 rounded-xl" />
      </div>
    </main>
  </div>
);

export const TableSkeleton = ({ rows = 5 }: { rows?: number }) => (
  <div className="space-y-3">
    <div className="flex gap-4 p-4">
      <Skeleton className="h-5 flex-1" />
      <Skeleton className="h-5 flex-1" />
      <Skeleton className="h-5 flex-1" />
      <Skeleton className="h-5 w-24" />
    </div>
    {Array.from({ length: rows }).map((_, i) => (
      <div key={i} className="flex gap-4 p-4 border-t border-border/30">
        <Skeleton className="h-5 flex-1" />
        <Skeleton className="h-5 flex-1" />
        <Skeleton className="h-5 flex-1" />
        <Skeleton className="h-5 w-24" />
      </div>
    ))}
  </div>
);

export const FormSkeleton = () => (
  <div className="space-y-6">
    <div className="form-section p-6">
      <Skeleton className="w-32 h-6 mb-4" />
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div><Skeleton className="w-20 h-4 mb-2" /><Skeleton className="h-12 rounded-xl" /></div>
        <div><Skeleton className="w-20 h-4 mb-2" /><Skeleton className="h-12 rounded-xl" /></div>
        <div><Skeleton className="w-20 h-4 mb-2" /><Skeleton className="h-12 rounded-xl" /></div>
        <div><Skeleton className="w-20 h-4 mb-2" /><Skeleton className="h-12 rounded-xl" /></div>
      </div>
    </div>
  </div>
);

export { Skeleton };
export default Skeleton;
