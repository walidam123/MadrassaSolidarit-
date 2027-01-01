import React, { useEffect, useState } from 'react';
import { ImagePlus, X } from 'lucide-react';

interface Props {
  label: string;
  helperText?: string;
  required?: boolean;
  disabled?: boolean;
  file: File | null;
  onChange: (file: File | null) => void;
}

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_BYTES = 5 * 1024 * 1024;

export const ImagePickerField: React.FC<Props> = ({
  label,
  helperText,
  required = true,
  disabled = false,
  file,
  onChange,
}) => {
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);

  useEffect(() => {
    if (!file) {
      setPreviewUrl(null);
      return;
    }
    const url = URL.createObjectURL(file);
    setPreviewUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [file]);

  const handleSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const picked = e.target.files?.[0] || null;
    e.target.value = '';
    setLocalError(null);
    if (!picked) return;

    if (!ALLOWED_TYPES.includes(picked.type)) {
      setLocalError('Format non pris en charge : choisissez une image JPEG, PNG ou WebP.');
      return;
    }
    if (picked.size > MAX_BYTES) {
      setLocalError('Image trop volumineuse : taille maximale autorisée 5 Mo.');
      return;
    }
    onChange(picked);
  };

  return (
    <div className="space-y-2">
      <label className="block text-xs font-medium text-slate-700">
        {label} {required && <span className="text-rose-600">*</span>}
      </label>

      {previewUrl && file ? (
        <div className="relative overflow-hidden rounded-xl border border-emerald-200 bg-slate-50">
          <img src={previewUrl} alt="Aperçu" className="h-44 w-full object-cover" />
          <div className="flex items-center justify-between bg-white px-3 py-2 text-xs">
            <span className="truncate font-medium text-slate-700">{file.name}</span>
            <button
              type="button"
              disabled={disabled}
              onClick={() => onChange(null)}
              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-rose-600 hover:bg-rose-50"
            >
              <X className="h-3.5 w-3.5" />
              Retirer
            </button>
          </div>
        </div>
      ) : (
        <label
          className={`flex cursor-pointer flex-col items-center justify-center gap-2 rounded-xl border-2 border-dashed px-4 py-6 text-center transition ${
            disabled
              ? 'cursor-not-allowed border-slate-200 bg-slate-100 text-slate-400'
              : 'border-slate-300 bg-slate-50/70 text-slate-600 hover:border-emerald-400 hover:bg-emerald-50/40'
          }`}
        >
          <ImagePlus className="h-7 w-7 text-emerald-600" />
          <div className="text-xs">
            <span className="font-semibold text-emerald-700">Cliquez pour sélectionner une image</span>
            <p className="mt-0.5 text-[11px] text-slate-500">
              {helperText || 'JPEG, PNG ou WebP • 5 Mo maximum'}
            </p>
          </div>
          <input
            type="file"
            accept="image/jpeg,image/png,image/webp"
            disabled={disabled}
            onChange={handleSelect}
            className="hidden"
          />
        </label>
      )}

      {localError && <p className="text-xs text-rose-600">{localError}</p>}
    </div>
  );
};
