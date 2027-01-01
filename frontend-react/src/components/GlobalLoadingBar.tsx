import React, { useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { subscribeHttpActivity } from '../api/http';

/**
 * Barre de progression globale + indicateur discret lorsqu'une operation prend plus de 400ms,
 * pour montrer a l'utilisateur que le systeme traite sa demande et n'est pas bloque.
 */
export const GlobalLoadingBar: React.FC = () => {
  const [activeCount, setActiveCount] = useState(0);
  const [showPill, setShowPill] = useState(false);

  useEffect(() => subscribeHttpActivity(setActiveCount), []);

  useEffect(() => {
    if (activeCount === 0) {
      setShowPill(false);
      return;
    }
    const timer = window.setTimeout(() => setShowPill(true), 400);
    return () => window.clearTimeout(timer);
  }, [activeCount]);

  if (activeCount === 0) return null;

  return (
    <>
      <div className="fixed inset-x-0 top-0 z-50 h-1 overflow-hidden bg-emerald-100">
        <div className="h-full w-1/3 animate-pulse bg-emerald-600" style={{ width: '65%' }} />
      </div>
      {showPill && (
        <div className="fixed bottom-4 left-4 z-40 inline-flex items-center gap-2 rounded-full border border-emerald-200 bg-white/95 px-3.5 py-2 text-xs font-medium text-emerald-900 shadow-md backdrop-blur">
          <Loader2 className="h-3.5 w-3.5 animate-spin text-emerald-600" />
          Traitement en cours…
        </div>
      )}
    </>
  );
};
