import React, { createContext, useCallback, useContext, useState } from 'react';
import { AlertCircle, CheckCircle2, Info, Loader2, X } from 'lucide-react';

type ToastKind = 'success' | 'error' | 'info' | 'loading';

interface ToastItem {
  id: number;
  kind: ToastKind;
  text: string;
}

interface ToastContextValue {
  success: (text: string) => void;
  error: (text: string) => void;
  info: (text: string) => void;
  loading: (text: string) => number;
  dismiss: (id: number) => void;
}

const ToastContext = createContext<ToastContextValue | undefined>(undefined);

let nextToastId = 1;

export const ToastProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [toasts, setToasts] = useState<ToastItem[]>([]);

  const dismiss = useCallback((id: number) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const push = useCallback(
    (kind: ToastKind, text: string, durationMs: number | null) => {
      const id = nextToastId++;
      setToasts((prev) => [...prev.slice(-3), { id, kind, text }]);
      if (durationMs !== null) {
        window.setTimeout(() => dismiss(id), durationMs);
      }
      return id;
    },
    [dismiss]
  );

  const success = useCallback((text: string) => { push('success', text, 4500); }, [push]);
  const error = useCallback((text: string) => { push('error', text, 6500); }, [push]);
  const info = useCallback((text: string) => { push('info', text, 4500); }, [push]);
  const loading = useCallback((text: string) => push('loading', text, null), [push]);

  return (
    <ToastContext.Provider value={{ success, error, info, loading, dismiss }}>
      {children}
      <div
        aria-live="polite"
        className="pointer-events-none fixed bottom-4 right-4 z-50 flex w-full max-w-sm flex-col gap-2 px-4 sm:px-0"
      >
        {toasts.map((t) => {
          const style =
            t.kind === 'success'
              ? 'border-emerald-200 bg-emerald-50 text-emerald-950'
              : t.kind === 'error'
              ? 'border-rose-200 bg-rose-50 text-rose-950'
              : 'border-sky-200 bg-white text-slate-800';
          return (
            <div
              key={t.id}
              className={`pointer-events-auto flex items-start gap-2.5 rounded-xl border p-3.5 text-xs shadow-lg ${style}`}
            >
              {t.kind === 'success' && <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />}
              {t.kind === 'error' && <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />}
              {t.kind === 'info' && <Info className="mt-0.5 h-4 w-4 shrink-0 text-sky-600" />}
              {t.kind === 'loading' && <Loader2 className="mt-0.5 h-4 w-4 shrink-0 animate-spin text-emerald-600" />}
              <p className="flex-1 leading-relaxed">{t.text}</p>
              <button
                type="button"
                onClick={() => dismiss(t.id)}
                className="rounded p-0.5 opacity-60 hover:opacity-100"
                aria-label="Fermer"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
};

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error('useToast doit être utilisé dans un ToastProvider');
  }
  return ctx;
}
