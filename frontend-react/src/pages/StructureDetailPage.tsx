import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Building2,
  CheckCircle2,
  Heart,
  Image as ImageIcon,
  MapPin,
  Package,
  School,
  X,
} from 'lucide-react';
import { mediaApi, needsApi, structuresApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';
import { PaginationBar } from '../components/PaginationBar';
import { GoogleMapEmbed } from '../components/GoogleMapEmbed';
import type { MediaFileResponse, NeedResponse, StructureResponse } from '../types';

export const StructureDetailPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const navigate = useNavigate();

  const [structure, setStructure] = useState<StructureResponse | null>(null);
  const [photos, setPhotos] = useState<MediaFileResponse[]>([]);
  const [lightboxUrl, setLightboxUrl] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Besoins de cette structure (pagination serveur 5 / 10)
  const [needs, setNeeds] = useState<NeedResponse[]>([]);
  const [needsPage, setNeedsPage] = useState(0);
  const [needsSize, setNeedsSize] = useState(5);
  const [needsTotal, setNeedsTotal] = useState(0);
  const [needsTotalPages, setNeedsTotalPages] = useState(0);

  useEffect(() => {
    if (!id) return;
    let active = true;
    setLoading(true);
    setError(null);
    Promise.all([
      structuresApi.getById(id),
      mediaApi.listForStructure(id).catch(() => [] as MediaFileResponse[]),
    ])
      .then(([struct, media]) => {
        if (!active) return;
        setStructure(struct);
        setPhotos(media.filter((m) => m.type === 'IMAGE'));
      })
      .catch((err) => {
        if (active) setError(extractErrorMessage(err));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [id]);

  const loadNeeds = useCallback(async () => {
    if (!id) return;
    try {
      const res = await needsApi.search({ structureId: id, page: needsPage, size: needsSize });
      setNeeds(res.content);
      setNeedsTotal(res.totalElements);
      setNeedsTotalPages(res.totalPages);
    } catch {
      setNeeds([]);
    }
  }, [id, needsPage, needsSize]);

  useEffect(() => {
    loadNeeds();
  }, [loadNeeds]);

  const handleContribute = (need: NeedResponse, mode: 'paypal' | 'material') => {
    if (!user) {
      navigate('/login');
      return;
    }
    navigate(`/donor?needId=${need.id}&tab=${mode}`);
  };

  if (loading) {
    return (
      <div className="space-y-4">
        <div className="card animate-pulse space-y-3">
          <div className="h-6 w-1/3 rounded bg-slate-200" />
          <div className="h-4 w-2/3 rounded bg-slate-100" />
          <div className="h-64 rounded-xl bg-slate-100" />
        </div>
      </div>
    );
  }

  if (error || !structure) {
    return (
      <div className="card space-y-4 py-10 text-center">
        <p className="text-sm font-semibold text-rose-700">
          {error || 'Établissement ou association introuvable.'}
        </p>
        <div>
          <Link to="/structures" className="btn-secondary !text-xs">
            <ArrowLeft className="h-3.5 w-3.5" />
            Retour à l’annuaire
          </Link>
        </div>
      </div>
    );
  }

  const primaryPhoto = photos.find((p) => p.primaryImage) || photos[0] || null;

  return (
    <div className="space-y-6">
      <div>
        <Link
          to="/structures"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Retour à l’annuaire des écoles & associations
        </Link>
      </div>

      {/* Presentation principale */}
      <section className="card overflow-hidden !p-0">
        <div className="grid lg:grid-cols-12">
          <div className="relative min-h-[220px] bg-slate-100 lg:col-span-5">
            {primaryPhoto ? (
              <button
                type="button"
                onClick={() => setLightboxUrl(mediaApi.publicFileUrl(primaryPhoto.id))}
                className="h-full w-full"
                title="Agrandir la photo"
              >
                <img
                  src={mediaApi.publicFileUrl(primaryPhoto.id)}
                  alt={structure.name}
                  className="h-full max-h-80 w-full object-cover"
                />
              </button>
            ) : (
              <div className="flex h-full min-h-[220px] flex-col items-center justify-center gap-2 text-slate-400">
                {structure.type === 'SCHOOL' ? <School className="h-12 w-12" /> : <Building2 className="h-12 w-12" />}
                <span className="text-xs">Aucune photo publiée pour le moment</span>
              </div>
            )}
          </div>

          <div className="space-y-4 p-6 lg:col-span-7">
            <div className="flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1 rounded-md bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-700">
                {structure.type === 'SCHOOL' ? <School className="h-3.5 w-3.5 text-emerald-600" /> : <Building2 className="h-3.5 w-3.5 text-emerald-600" />}
                {structure.type === 'SCHOOL' ? 'Établissement scolaire' : 'Association partenaire'}
              </span>
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-700">
                <CheckCircle2 className="h-3.5 w-3.5" />
                Structure vérifiée
              </span>
            </div>

            <h1 className="text-2xl font-extrabold text-slate-900">{structure.name}</h1>

            <div className="rounded-xl border border-slate-200 bg-slate-50/80 p-3.5 text-xs text-slate-700">
              <div className="flex items-start gap-2">
                <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
                <div className="space-y-0.5">
                  <p className="font-semibold text-slate-900">Adresse & localisation</p>
                  {structure.address && <p>{structure.address}</p>}
                  <p className="text-slate-600">
                    {structure.city}
                    {structure.province ? `, ${structure.province}` : ''} — {structure.region}, Maroc
                  </p>
                </div>
              </div>
            </div>

            {structure.description ? (
              <div className="space-y-1">
                <h2 className="text-xs font-bold uppercase tracking-wide text-slate-500">Présentation</h2>
                <p className="whitespace-pre-line text-sm leading-relaxed text-slate-700">{structure.description}</p>
              </div>
            ) : (
              <p className="text-xs italic text-slate-500">
                Aucune présentation détaillée n’a encore été ajoutée par cet établissement.
              </p>
            )}
          </div>
        </div>
      </section>

      {/* Carte Google Maps */}
      <section className="card space-y-3">
        <div>
          <h2 className="text-base font-bold text-slate-900">Localisation sur Google Maps</h2>
          <p className="text-xs text-slate-500">
            Repérez facilement l’établissement pour préparer une visite, une collecte ou une livraison solidaire.
          </p>
        </div>
        <GoogleMapEmbed
          name={structure.name}
          address={structure.address}
          city={structure.city}
          province={structure.province}
          region={structure.region}
          latitude={structure.latitude}
          longitude={structure.longitude}
          heightClass="h-80"
        />
      </section>

      {/* Galerie photos */}
      {photos.length > 0 && (
        <section className="card space-y-3">
          <div className="flex items-center gap-2">
            <ImageIcon className="h-4 w-4 text-emerald-600" />
            <h2 className="text-base font-bold text-slate-900">Galerie photos ({photos.length})</h2>
          </div>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4">
            {photos.map((photo) => {
              const url = mediaApi.publicFileUrl(photo.id);
              return (
                <button
                  key={photo.id}
                  type="button"
                  onClick={() => setLightboxUrl(url)}
                  className="group overflow-hidden rounded-xl border border-slate-200 bg-slate-50 text-left"
                >
                  <img
                    src={url}
                    alt={photo.originalName}
                    className="h-32 w-full object-cover transition group-hover:scale-105"
                  />
                </button>
              );
            })}
          </div>
        </section>
      )}

      {/* Besoins de cet etablissement */}
      <section className="card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-base font-bold text-slate-900">
              Besoins publiés par {structure.name} ({needsTotal})
            </h2>
            <p className="text-xs text-slate-500">
              Soutenez directement cet établissement par un don matériel ou financier via PayPal.
            </p>
          </div>
        </div>

        {needs.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
            Cet établissement n’a pas encore publié de besoin scolaire.
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2">
            {needs.map((need) => {
              const qtyPct = Math.min(100, Math.round((need.coveredQuantity / Math.max(1, need.requiredQuantity)) * 100));
              const finPct =
                need.acceptsFinancial && need.targetAmount
                  ? Math.min(100, Math.round((need.collectedAmount / Math.max(1, need.targetAmount)) * 100))
                  : null;
              const canDonate = need.status === 'OPEN' || need.status === 'PARTIALLY_COVERED';
              return (
                <div key={need.id} className="flex flex-col justify-between space-y-3 rounded-xl border border-slate-200 p-4">
                  <div className="space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                        {need.categoryName}
                      </span>
                      <div className="flex items-center gap-1.5">
                        <StatusBadge value={need.priority} />
                        <StatusBadge value={need.status} />
                      </div>
                    </div>
                    <h3 className="text-sm font-bold text-slate-900">{need.title}</h3>
                    {need.description && <p className="line-clamp-2 text-xs text-slate-600">{need.description}</p>}

                    <div className="space-y-1 pt-1">
                      <div className="flex justify-between text-[11px]">
                        <span className="font-medium text-slate-700">Matériel</span>
                        <span className="text-slate-600">
                          {need.coveredQuantity} / {need.requiredQuantity} u. ({qtyPct}%)
                        </span>
                      </div>
                      <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100">
                        <div className="h-full rounded-full bg-indigo-600" style={{ width: `${qtyPct}%` }} />
                      </div>
                    </div>

                    {finPct !== null && need.targetAmount && (
                      <div className="space-y-1">
                        <div className="flex justify-between text-[11px]">
                          <span className="font-medium text-emerald-700">Financement PayPal</span>
                          <span className="text-slate-600">
                            {need.collectedAmount} / {need.targetAmount} MAD ({finPct}%)
                          </span>
                        </div>
                        <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100">
                          <div className="h-full rounded-full bg-emerald-600" style={{ width: `${finPct}%` }} />
                        </div>
                      </div>
                    )}
                  </div>

                  {canDonate && (
                    <div className="flex flex-wrap gap-2 border-t border-slate-100 pt-3">
                      <button
                        onClick={() => handleContribute(need, 'material')}
                        className="btn-secondary flex-1 !py-1.5 !text-xs"
                      >
                        <Package className="h-3.5 w-3.5" />
                        Don matériel
                      </button>
                      {need.acceptsFinancial && (
                        <button
                          onClick={() => handleContribute(need, 'paypal')}
                          className="btn-primary flex-1 !py-1.5 !text-xs"
                        >
                          <Heart className="h-3.5 w-3.5" />
                          Don PayPal
                        </button>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}

        <PaginationBar
          page={needsPage}
          size={needsSize}
          totalElements={needsTotal}
          totalPages={needsTotalPages}
          onPageChange={setNeedsPage}
          onSizeChange={(next) => {
            setNeedsSize(next);
            setNeedsPage(0);
          }}
        />
      </section>

      {/* Lightbox photo */}
      {lightboxUrl && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/80 p-4"
          onClick={() => setLightboxUrl(null)}
        >
          <div className="relative max-h-[90vh] max-w-4xl" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              onClick={() => setLightboxUrl(null)}
              className="absolute -right-2 -top-2 rounded-full bg-white p-1.5 text-slate-800 shadow hover:bg-slate-100"
              aria-label="Fermer"
            >
              <X className="h-4 w-4" />
            </button>
            <img src={lightboxUrl} alt={structure.name} className="max-h-[85vh] rounded-xl object-contain shadow-2xl" />
          </div>
        </div>
      )}
    </div>
  );
};
