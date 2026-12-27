import React, { useCallback, useEffect, useRef, useState } from 'react';
import { ExternalLink, FileText, ImagePlus, Star, Trash2, Upload } from 'lucide-react';
import { mediaApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import type { MediaFileResponse } from '../types';

interface Props {
  structureId: string;
  editable?: boolean;
  /** Appele avec les compteurs a jour (chargement initial + apres ajout/suppression). */
  onMediaChange?: (counts: { images: number; documents: number }) => void;
  /** Appele uniquement apres une modification utilisateur (ajout ou suppression de fichier). */
  onMutated?: () => void;
}

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} o`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} Ko`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} Mo`;
}

export const StructureMediaManager: React.FC<Props> = ({
  structureId,
  editable = true,
  onMediaChange,
  onMutated,
}) => {
  const [files, setFiles] = useState<MediaFileResponse[]>([]);
  const [initialLoading, setInitialLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Refs stables pour eviter toute boucle de rechargement si le parent passe une fonction inline
  const onMediaChangeRef = useRef(onMediaChange);
  onMediaChangeRef.current = onMediaChange;
  const onMutatedRef = useRef(onMutated);
  onMutatedRef.current = onMutated;

  const loadFiles = useCallback(async () => {
    try {
      const list = await mediaApi.listForStructure(structureId);
      setFiles(list);
      onMediaChangeRef.current?.({
        images: list.filter((f) => f.type === 'IMAGE').length,
        documents: list.filter((f) => f.type === 'DOCUMENT').length,
      });
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setInitialLoading(false);
    }
  }, [structureId]);

  useEffect(() => {
    setInitialLoading(true);
    loadFiles();
  }, [loadFiles]);

  const images = files.filter((f) => f.type === 'IMAGE');
  const documents = files.filter((f) => f.type === 'DOCUMENT');

  const handleUploadImages = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const selected = e.target.files ? Array.from(e.target.files) : [];
    e.target.value = '';
    if (selected.length === 0) return;

    setBusy(true);
    setError(null);
    try {
      for (const file of selected) {
        await mediaApi.uploadImage(structureId, file);
      }
      await loadFiles();
      onMutatedRef.current?.();
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const handleUploadDocuments = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const selected = e.target.files ? Array.from(e.target.files) : [];
    e.target.value = '';
    if (selected.length === 0) return;

    setBusy(true);
    setError(null);
    try {
      for (const file of selected) {
        await mediaApi.uploadDocument(structureId, file);
      }
      await loadFiles();
      onMutatedRef.current?.();
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const handleMarkPrimary = async (id: string) => {
    setBusy(true);
    setError(null);
    try {
      await mediaApi.markPrimary(id);
      await loadFiles();
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (id: string) => {
    setBusy(true);
    setError(null);
    try {
      await mediaApi.deleteFile(id);
      await loadFiles();
      onMutatedRef.current?.();
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">{error}</div>
      )}

      {/* SECTION 1 : DOCUMENTS PDF OFFICIELS (PRIVES) */}
      <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50/70 p-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-bold text-slate-900">
              Justificatifs officiels au format PDF ({documents.length} / 5)
            </h3>
            <p className="text-xs text-slate-500">
              Récépissé d’association, arrêté d’ouverture ou attestation ministérielle (privés, max 10 Mo par PDF —{' '}
              <strong>au moins 1 PDF requis</strong> pour l’approbation).
            </p>
          </div>

          {editable && documents.length < 5 && (
            <label className="btn-primary cursor-pointer !py-1.5 !text-xs">
              <Upload className="h-3.5 w-3.5" />
              {busy ? 'Envoi...' : 'Ajouter un PDF'}
              <input
                type="file"
                accept="application/pdf,.pdf"
                multiple
                disabled={busy}
                onChange={handleUploadDocuments}
                className="hidden"
              />
            </label>
          )}
        </div>

        {initialLoading ? (
          <p className="text-xs text-slate-400">Chargement des documents...</p>
        ) : documents.length === 0 ? (
          <div className="rounded-lg border border-dashed border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
            Aucun justificatif PDF déposé pour le moment. L’administration ne pourra pas valider la structure tant
            qu’au moins un document PDF n’est pas fourni.
          </div>
        ) : (
          <div className="divide-y divide-slate-200 rounded-lg border border-slate-200 bg-white">
            {documents.map((doc) => (
              <div key={doc.id} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2.5 text-xs">
                <div className="flex items-center gap-2.5">
                  <FileText className="h-4 w-4 shrink-0 text-rose-600" />
                  <div>
                    <p className="font-semibold text-slate-800">{doc.originalName}</p>
                    <p className="text-[11px] text-slate-500">
                      {formatBytes(doc.size)} • Déposé le {new Date(doc.uploadedAt).toLocaleDateString('fr-FR')}
                    </p>
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => mediaApi.openPrivateDocument(doc.id, doc.originalName)}
                    className="btn-secondary !px-2.5 !py-1 !text-xs"
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    Consulter
                  </button>
                  {editable && (
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => handleDelete(doc.id)}
                      className="rounded-lg p-1.5 text-rose-600 hover:bg-rose-50"
                      title="Supprimer ce document"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* SECTION 2 : GALERIE PHOTOS DE LA STRUCTURE (PUBLIQUES) */}
      <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-bold text-slate-900">
              Photos de présentation de l’école / association ({images.length} / 6)
            </h3>
            <p className="text-xs text-slate-500">
              JPEG, PNG ou WebP (max 5 Mo). La photo principale illustre vos besoins dans le catalogue public.
            </p>
          </div>

          {editable && images.length < 6 && (
            <label className="btn-secondary cursor-pointer !py-1.5 !text-xs">
              <ImagePlus className="h-3.5 w-3.5" />
              {busy ? 'Envoi...' : 'Ajouter des photos'}
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                multiple
                disabled={busy}
                onChange={handleUploadImages}
                className="hidden"
              />
            </label>
          )}
        </div>

        {initialLoading ? (
          <p className="text-xs text-slate-400">Chargement de la galerie...</p>
        ) : images.length === 0 ? (
          <p className="text-xs text-slate-500">Aucune photo ajoutée pour le moment.</p>
        ) : (
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
            {images.map((img) => (
              <div
                key={img.id}
                className={`group relative overflow-hidden rounded-xl border ${
                  img.primaryImage ? 'border-emerald-500 ring-2 ring-emerald-500/20' : 'border-slate-200'
                }`}
              >
                <img
                  src={mediaApi.publicFileUrl(img.id)}
                  alt={img.originalName}
                  className="h-32 w-full object-cover"
                />
                {img.primaryImage && (
                  <span className="absolute left-2 top-2 inline-flex items-center gap-1 rounded-full bg-emerald-600 px-2 py-0.5 text-[10px] font-semibold text-white shadow">
                    <Star className="h-2.5 w-2.5 fill-current" />
                    Principale
                  </span>
                )}
                <div className="flex items-center justify-between bg-white px-2.5 py-1.5 text-[11px]">
                  <span className="truncate text-slate-600" title={img.originalName}>
                    {img.originalName}
                  </span>
                  {editable && (
                    <div className="flex shrink-0 items-center gap-1">
                      {!img.primaryImage && (
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => handleMarkPrimary(img.id)}
                          className="rounded px-1.5 py-0.5 font-medium text-emerald-700 hover:bg-emerald-50"
                          title="Définir comme photo principale"
                        >
                          Principale
                        </button>
                      )}
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => handleDelete(img.id)}
                        className="rounded p-1 text-rose-600 hover:bg-rose-50"
                        title="Supprimer cette photo"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
