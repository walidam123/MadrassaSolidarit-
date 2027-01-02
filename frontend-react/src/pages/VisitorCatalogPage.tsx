import React, { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Building2, CheckCircle2, Filter, Heart, MapPin, Package, Search, Sparkles } from 'lucide-react';
import { analyticsApi, mediaApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';
import { PaginationBar } from '../components/PaginationBar';
import {
  MOROCCAN_REGIONS,
  type CategoryResponse,
  type NeedResponse,
  type NeedStatus,
  type PriorityLevel,
  type PublicImpactSummary,
} from '../types';

export const VisitorCatalogPage: React.FC = () => {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [impact, setImpact] = useState<PublicImpactSummary | null>(null);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [needs, setNeeds] = useState<NeedResponse[]>([]);
  const [needCoverImages, setNeedCoverImages] = useState<Record<string, string | null>>({});
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Filtres multicriteres (RF-07)
  const [q, setQ] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [region, setRegion] = useState('');
  const [priority, setPriority] = useState<PriorityLevel | ''>('');
  const [status, setStatus] = useState<NeedStatus | ''>('');
  const [financialOnly, setFinancialOnly] = useState(false);

  useEffect(() => {
    needsApi.listCategories().then(setCategories).catch(() => {});
    analyticsApi.publicSummary().then(setImpact).catch(() => {});
  }, []);

  const fetchNeeds = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await needsApi.search({
        q: q.trim() || undefined,
        categoryId: categoryId || undefined,
        region: region || undefined,
        priority,
        status,
        acceptsFinancial: financialOnly ? true : undefined,
        page,
        size: pageSize,
      });
      setNeeds(res.content);
      setTotalPages(res.totalPages);
      setTotalElements(res.totalElements);
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [q, categoryId, region, priority, status, financialOnly, page, pageSize]);

  useEffect(() => {
    fetchNeeds();
  }, [fetchNeeds]);

  useEffect(() => {
    const missingNeeds = needs.filter((n) => !(n.id in needCoverImages));
    if (missingNeeds.length === 0) return;
    let active = true;
    Promise.all(
      missingNeeds.map(async (need) => {
        try {
          // 1. Priorite a l'image d'exemple specifique au besoin
          const needFiles = await mediaApi.listForNeed(need.id);
          const needImg = needFiles.find((f) => f.type === 'IMAGE');
          if (needImg) {
            return [need.id, mediaApi.publicFileUrl(needImg.id)] as const;
          }
          // 2. Sinon photo principale de l'ecole / association
          const structFiles = await mediaApi.listForStructure(need.beneficiaryStructureId);
          const primary =
            structFiles.find((f) => f.type === 'IMAGE' && f.primaryImage) ||
            structFiles.find((f) => f.type === 'IMAGE');
          return [need.id, primary ? mediaApi.publicFileUrl(primary.id) : null] as const;
        } catch {
          return [need.id, null] as const;
        }
      })
    ).then((entries) => {
      if (active) {
        setNeedCoverImages((prev) => ({ ...prev, ...Object.fromEntries(entries) }));
      }
    });
    return () => {
      active = false;
    };
  }, [needs, needCoverImages]);

  const handleContribute = (need: NeedResponse, mode: 'paypal' | 'material') => {
    if (!user) {
      navigate('/login');
      return;
    }
    navigate(`/donor?needId=${need.id}&tab=${mode}`);
  };

  const resetFilters = () => {
    setQ('');
    setCategoryId('');
    setRegion('');
    setPriority('');
    setStatus('');
    setFinancialOnly(false);
    setPage(0);
  };

  return (
    <div className="space-y-8">
      {/* Hero & Public Impact KPIs (CU-01 / CU-03) */}
      <section className="overflow-hidden rounded-2xl bg-gradient-to-br from-emerald-800 via-emerald-700 to-teal-800 p-6 text-white shadow-md sm:p-10">
        <div className="grid items-center gap-8 lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-7">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-medium text-emerald-50">
              <Sparkles className="h-3.5 w-3.5" />
              Solidarité éducative au Maroc • Traçabilité bout-en-bout
            </span>
            <h1 className="text-2xl font-extrabold tracking-tight sm:text-4xl">
              Équipons ensemble les écoles et associations qui en ont besoin
            </h1>
            <p className="max-w-2xl text-sm text-emerald-100 sm:text-base">
              Consultez les besoins vérifiés en fournitures, manuels et matériel informatique, contribuez en nature
              ou par paiement sécurisé <strong>PayPal Checkout</strong>, et suivez chaque don jusqu’à la confirmation
              de réception.
            </p>
            {!user && (
              <div className="flex flex-wrap gap-3 pt-1">
                <button
                  onClick={() => navigate('/register')}
                  className="rounded-lg bg-white px-4 py-2.5 text-sm font-semibold text-emerald-800 shadow hover:bg-emerald-50"
                >
                  Devenir Donateur ou Inscrire une École
                </button>
                <button
                  onClick={() => navigate('/login')}
                  className="rounded-lg border border-white/30 bg-white/10 px-4 py-2.5 text-sm font-medium text-white hover:bg-white/20"
                >
                  Se connecter
                </button>
              </div>
            )}
          </div>

          <div className="grid grid-cols-2 gap-3 lg:col-span-5">
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Structures validées</p>
              <p className="mt-1 text-2xl font-bold">{impact?.validatedStructures ?? 0}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Besoins satisfaits</p>
              <p className="mt-1 text-2xl font-bold">
                {impact?.satisfiedNeeds ?? 0}
                <span className="text-sm font-normal text-emerald-200"> / {impact?.totalNeeds ?? 0}</span>
              </p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Matériel couvert</p>
              <p className="mt-1 text-2xl font-bold">{impact?.totalMaterialUnits ?? 0} unités</p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Fonds PayPal collectés</p>
              <p className="mt-1 text-2xl font-bold">
                {Number(impact?.totalPaypalAmountMad ?? 0).toLocaleString('fr-FR')} MAD
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Filter Bar (CU-02 / RF-07) */}
      <section className="card space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-slate-800">
            <Filter className="h-4 w-4 text-emerald-600" />
            Filtrer les besoins scolaires ({totalElements} résultat{totalElements > 1 ? 's' : ''})
          </div>
          <button onClick={resetFilters} className="text-xs font-medium text-emerald-700 hover:underline">
            Réinitialiser les filtres
          </button>
        </div>

        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={q}
              onChange={(e) => {
                setQ(e.target.value);
                setPage(0);
              }}
              placeholder="Rechercher un besoin..."
              className="input-field !pl-9"
            />
          </div>

          <select
            value={categoryId}
            onChange={(e) => {
              setCategoryId(e.target.value);
              setPage(0);
            }}
            className="input-field"
          >
            <option value="">Toutes les catégories</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>

          <select
            value={region}
            onChange={(e) => {
              setRegion(e.target.value);
              setPage(0);
            }}
            className="input-field"
          >
            <option value="">Toutes les régions</option>
            {MOROCCAN_REGIONS.map((r) => (
              <option key={r} value={r}>
                {r}
              </option>
            ))}
          </select>

          <select
            value={priority}
            onChange={(e) => {
              setPriority(e.target.value as PriorityLevel | '');
              setPage(0);
            }}
            className="input-field"
          >
            <option value="">Toutes les priorités</option>
            <option value="URGENT">Urgent</option>
            <option value="HIGH">Priorité haute</option>
            <option value="MEDIUM">Priorité moyenne</option>
            <option value="LOW">Priorité basse</option>
          </select>

          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value as NeedStatus | '');
              setPage(0);
            }}
            className="input-field"
          >
            <option value="">Tous les statuts</option>
            <option value="OPEN">Ouvert</option>
            <option value="PARTIALLY_COVERED">Partiellement couvert</option>
            <option value="SATISFIED">Satisfait</option>
          </select>
        </div>

        <label className="inline-flex cursor-pointer items-center gap-2 text-xs text-slate-600">
          <input
            type="checkbox"
            checked={financialOnly}
            onChange={(e) => {
              setFinancialOnly(e.target.checked);
              setPage(0);
            }}
            className="h-4 w-4 rounded border-slate-300 text-emerald-600 focus:ring-emerald-500"
          />
          Afficher uniquement les besoins éligibles au don financier en ligne (PayPal)
        </label>
      </section>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">{error}</div>
      )}

      {/* Needs Cards */}
      {loading ? (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {[1, 2, 3].map((k) => (
            <div key={k} className="card animate-pulse space-y-3">
              <div className="h-32 rounded-lg bg-slate-200" />
              <div className="h-4 w-2/3 rounded bg-slate-200" />
              <div className="h-3 w-full rounded bg-slate-100" />
              <div className="h-2 w-full rounded bg-slate-100" />
            </div>
          ))}
        </div>
      ) : needs.length === 0 ? (
        <div className="card py-12 text-center text-sm text-slate-500">
          Aucun besoin scolaire ne correspond aux critères sélectionnés.
        </div>
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {needs.map((need) => {
            const qtyPct = Math.min(100, Math.round((need.coveredQuantity / Math.max(1, need.requiredQuantity)) * 100));
            const finPct =
              need.acceptsFinancial && need.targetAmount
                ? Math.min(100, Math.round((need.collectedAmount / Math.max(1, need.targetAmount)) * 100))
                : null;
            const canDonate = need.status === 'OPEN' || need.status === 'PARTIALLY_COVERED';

            const coverUrl = needCoverImages[need.id];

            return (
              <article key={need.id} className="card flex flex-col justify-between space-y-4 overflow-hidden">
                <div className="space-y-3">
                  {coverUrl && (
                    <div className="-mx-5 -mt-5 mb-2 h-36 overflow-hidden border-b border-slate-100">
                      <img src={coverUrl} alt={need.title} className="h-full w-full object-cover" />
                    </div>
                  )}
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                      {need.categoryName}
                    </span>
                    <div className="flex items-center gap-1.5">
                      <StatusBadge value={need.priority} />
                      <StatusBadge value={need.status} />
                    </div>
                  </div>

                  <h2 className="text-base font-bold text-slate-900">{need.title}</h2>
                  {need.beneficiaryStructureName && (
                    <Link
                      to={`/structures/${need.beneficiaryStructureId}`}
                      className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-800 hover:text-emerald-600 hover:underline"
                      title="Voir la fiche de l'établissement et sa localisation Google Maps"
                    >
                      <Building2 className="h-3.5 w-3.5 text-emerald-600" />
                      <span>{need.beneficiaryStructureName}</span>
                    </Link>
                  )}
                  {need.description && (
                    <p className="line-clamp-2 text-xs text-slate-600">{need.description}</p>
                  )}

                  <div className="flex items-center gap-1.5 text-xs text-slate-500">
                    <MapPin className="h-3.5 w-3.5 text-emerald-600" />
                    <span>
                      {need.city} • {need.region}
                    </span>
                  </div>

                  {/* Material coverage bar */}
                  <div className="space-y-1 pt-1">
                    <div className="flex justify-between text-xs">
                      <span className="font-medium text-slate-700">Couverture matérielle</span>
                      <span className="text-slate-600">
                        {need.coveredQuantity} / {need.requiredQuantity} unités ({qtyPct}%)
                      </span>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                      <div className="h-full rounded-full bg-indigo-600" style={{ width: `${qtyPct}%` }} />
                    </div>
                  </div>

                  {/* Financial PayPal coverage bar */}
                  {finPct !== null && need.targetAmount && (
                    <div className="space-y-1">
                      <div className="flex justify-between text-xs">
                        <span className="font-medium text-emerald-700">Financement PayPal</span>
                        <span className="text-slate-600">
                          {need.collectedAmount} / {need.targetAmount} MAD ({finPct}%)
                        </span>
                      </div>
                      <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                        <div className="h-full rounded-full bg-emerald-600" style={{ width: `${finPct}%` }} />
                      </div>
                    </div>
                  )}
                </div>

                <div className="border-t border-slate-100 pt-3">
                  {canDonate ? (
                    <div className="flex flex-wrap gap-2">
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
                  ) : (
                    <div className="flex items-center justify-center gap-1.5 text-xs font-medium text-emerald-700">
                      <CheckCircle2 className="h-4 w-4" />
                      Besoin clôturé / satisfait
                    </div>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {/* Pagination serveur (5 ou 10 besoins par page) */}
      <PaginationBar
        page={page}
        size={pageSize}
        totalElements={totalElements}
        totalPages={totalPages}
        loading={loading}
        onPageChange={setPage}
        onSizeChange={(next) => {
          setPageSize(next);
          setPage(0);
        }}
      />
    </div>
  );
};
