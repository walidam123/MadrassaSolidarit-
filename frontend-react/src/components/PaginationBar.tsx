import React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

interface PaginationBarProps {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  loading?: boolean;
  sizeOptions?: number[];
  onPageChange: (nextPage: number) => void;
  onSizeChange?: (nextSize: number) => void;
}

/**
 * Barre de pagination serveur reutilisable (5 ou 10 elements par page).
 * Affiche la plage courante, le selecteur de taille et les boutons de navigation.
 */
export const PaginationBar: React.FC<PaginationBarProps> = ({
  page,
  size,
  totalElements,
  totalPages,
  loading = false,
  sizeOptions = [5, 10],
  onPageChange,
  onSizeChange,
}) => {
  if (totalElements === 0) {
    return null;
  }

  const safeTotalPages = Math.max(1, totalPages);
  const startItem = page * size + 1;
  const endItem = Math.min((page + 1) * size, totalElements);

  const pageNumbers: Array<number | 'ellipsis'> = [];
  if (safeTotalPages <= 5) {
    for (let i = 0; i < safeTotalPages; i++) pageNumbers.push(i);
  } else {
    pageNumbers.push(0);
    if (page > 2) pageNumbers.push('ellipsis');
    const from = Math.max(1, page - 1);
    const to = Math.min(safeTotalPages - 2, page + 1);
    for (let i = from; i <= to; i++) pageNumbers.push(i);
    if (page < safeTotalPages - 3) pageNumbers.push('ellipsis');
    pageNumbers.push(safeTotalPages - 1);
  }

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3 text-xs text-slate-600">
      <div className="flex flex-wrap items-center gap-3">
        <span>
          Affichage <strong>{startItem}–{endItem}</strong> sur <strong>{totalElements}</strong>
        </span>
        {onSizeChange && (
          <label className="inline-flex items-center gap-1.5 text-slate-500">
            <span>Par page :</span>
            <select
              value={size}
              disabled={loading}
              onChange={(e) => onSizeChange(Number(e.target.value))}
              className="rounded-lg border border-slate-200 bg-white px-2 py-1 text-xs font-medium text-slate-700 focus:border-emerald-500 focus:outline-none"
            >
              {sizeOptions.map((opt) => (
                <option key={opt} value={opt}>
                  {opt}
                </option>
              ))}
            </select>
          </label>
        )}
      </div>

      {safeTotalPages > 1 && (
        <div className="flex items-center gap-1">
          <button
            type="button"
            disabled={loading || page <= 0}
            onClick={() => onPageChange(Math.max(0, page - 1))}
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
          >
            <ChevronLeft className="h-3.5 w-3.5" />
            Précédent
          </button>

          {pageNumbers.map((item, idx) =>
            item === 'ellipsis' ? (
              <span key={`e-${idx}`} className="px-1.5 text-slate-400">
                …
              </span>
            ) : (
              <button
                key={item}
                type="button"
                disabled={loading}
                onClick={() => onPageChange(item)}
                className={`min-w-[30px] rounded-lg px-2 py-1.5 font-semibold transition-colors ${
                  item === page
                    ? 'bg-emerald-600 text-white shadow-sm'
                    : 'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                {item + 1}
              </button>
            )
          )}

          <button
            type="button"
            disabled={loading || page + 1 >= safeTotalPages}
            onClick={() => onPageChange(Math.min(safeTotalPages - 1, page + 1))}
            className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
          >
            Suivant
            <ChevronRight className="h-3.5 w-3.5" />
          </button>
        </div>
      )}
    </div>
  );
};
