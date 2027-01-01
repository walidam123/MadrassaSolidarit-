import React from 'react';

const LABELS: Record<string, { label: string; cls: string }> = {
  // Statuts de besoin
  OPEN: { label: 'Ouvert', cls: 'bg-blue-50 text-blue-700 ring-blue-600/20' },
  PARTIALLY_COVERED: { label: 'Partiellement couvert', cls: 'bg-amber-50 text-amber-700 ring-amber-600/20' },
  SATISFIED: { label: 'Satisfait', cls: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20' },
  CLOSED: { label: 'Clôturé', cls: 'bg-slate-100 text-slate-700 ring-slate-500/20' },
  CANCELLED: { label: 'Annulé', cls: 'bg-rose-50 text-rose-700 ring-rose-600/20' },

  // Priorites
  LOW: { label: 'Priorité basse', cls: 'bg-slate-100 text-slate-600 ring-slate-500/20' },
  MEDIUM: { label: 'Priorité moyenne', cls: 'bg-sky-50 text-sky-700 ring-sky-600/20' },
  HIGH: { label: 'Priorité haute', cls: 'bg-orange-50 text-orange-700 ring-orange-600/20' },
  URGENT: { label: 'Urgent', cls: 'bg-red-50 text-red-700 ring-red-600/20' },

  // Validation structure
  PENDING: { label: 'En attente', cls: 'bg-amber-50 text-amber-700 ring-amber-600/20' },
  APPROVED: { label: 'Validée', cls: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20' },
  REJECTED: { label: 'Refusée', cls: 'bg-rose-50 text-rose-700 ring-rose-600/20' },

  // Dons materiels
  PROPOSED: { label: 'Proposé', cls: 'bg-indigo-50 text-indigo-700 ring-indigo-600/20' },
  ACCEPTED: { label: 'Accepté', cls: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20' },
  IN_COLLECTION: { label: 'En collecte', cls: 'bg-amber-50 text-amber-700 ring-amber-600/20' },
  COLLECTED: { label: 'Collecté', cls: 'bg-cyan-50 text-cyan-700 ring-cyan-600/20' },
  DISTRIBUTED: { label: 'Distribué', cls: 'bg-teal-50 text-teal-700 ring-teal-600/20' },
  IN_DELIVERY: { label: 'En livraison', cls: 'bg-sky-50 text-sky-700 ring-sky-600/20' },

  // Dons PayPal
  INITIATED: { label: 'Initié', cls: 'bg-slate-100 text-slate-700 ring-slate-500/20' },
  COMPLETED: { label: 'Confirmé', cls: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20' },
  FAILED: { label: 'Échoué', cls: 'bg-rose-50 text-rose-700 ring-rose-600/20' },
  REFUNDED: { label: 'Remboursé', cls: 'bg-purple-50 text-purple-700 ring-purple-600/20' },

  // Collectes
  PLANNED: { label: 'Planifiée', cls: 'bg-blue-50 text-blue-700 ring-blue-600/20' },
  IN_PROGRESS: { label: 'En cours', cls: 'bg-amber-50 text-amber-700 ring-amber-600/20' },

  // Sources
  MATERIAL_DONATION: { label: 'Don matériel', cls: 'bg-indigo-50 text-indigo-700 ring-indigo-600/20' },
};

export const StatusBadge: React.FC<{ value: string }> = ({ value }) => {
  const meta = LABELS[value] || { label: value, cls: 'bg-slate-100 text-slate-700 ring-slate-500/20' };
  return (
    <span className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${meta.cls}`}>
      {meta.label}
    </span>
  );
};
