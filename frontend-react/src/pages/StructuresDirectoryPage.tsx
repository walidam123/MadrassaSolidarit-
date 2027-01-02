import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Building2, CheckCircle2, ExternalLink, Filter, MapPin, School, Search } from 'lucide-react';
import { mediaApi, structuresApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { PaginationBar } from '../components/PaginationBar';
import { buildGoogleMapsOpenUrl, buildGoogleMapsQuery } from '../components/GoogleMapEmbed';
import { MOROCCAN_REGIONS, type StructureResponse, type StructureType } from '../types';

export const StructuresDirectoryPage: React.FC = () => {
  const [structures, setStructures] = useState<StructureResponse[]>([]);
  const [coverImages, setCoverImages] = useState<Record<string, string | null>>({});
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [q, setQ] = useState('');
  const [region, setRegion] = useState('');
  const [type, setType] = useState<StructureType | ''>('');

  const fetchStructures = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await structuresApi.list({
        q: q.trim() || undefined,
        region: region || undefined,
        type,
        page,
        size: pageSize,
      });
      setStructures(res.content);
      setTotalElements(res.totalElements);
      setTotalPages(res.totalPages);
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [q, region, type, page, pageSize]);

  useEffect(() => {
    fetchStructures();
  }, [fetchStructures]);

  useEffect(() => {
    const missing = structures.map((s) => s.id).filter((id) => !(id in coverImages));
    if (missing.length === 0) return;
    let active = true;
    Promise.all(
      missing.map(async (id) => {
        try {
          const files = await mediaApi.listForStructure(id);
          const primary =
            files.find((f) => f.type === 'IMAGE' && f.primaryImage) ||
            files.find((f) => f.type === 'IMAGE');
          return [id, primary ? mediaApi.publicFileUrl(primary.id) : null] as const;
        } catch {
          return [id, null] as const;
        }
      })
    ).then((entries) => {
      if (active) setCoverImages((prev) => ({ ...prev, ...Object.fromEntries(entries) }));
    });
    return () => {
      active = false;
    };
  }, [structures, coverImages]);

  const resetFilters = () => {
    setQ('');
    setRegion('');
    setType('');
    setPage(0);
  };

  return (
    <div className="space-y-6">
      {/* En-tete */}
      <section className="rounded-2xl bg-gradient-to-br from-emerald-800 via-emerald-700 to-teal-800 p-6 text-white shadow-md sm:p-8">
        <div className="max-w-3xl space-y-2.5">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-medium text-emerald-50">
            <CheckCircle2 className="h-3.5 w-3.5" />
            Établissements & Associations vérifiés sur justificatifs officiels
          </span>
          <h1 className="text-2xl font-extrabold tracking-tight sm:text-3xl">
            Écoles & Associations partenaires
          </h1>
          <p className="text-sm text-emerald-100">
            Découvrez les établissements scolaires et associations validés sur MadrassaSolidarité, consultez leur
            présentation, leur galerie photos, leurs besoins en cours et leur localisation exacte sur{' '}
            <strong>Google Maps</strong>.
          </p>
        </div>
      </section>

      {/* Filtres */}
      <section className="card space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-slate-800">
            <Filter className="h-4 w-4 text-emerald-600" />
            Rechercher une école ou une association ({totalElements} structure{totalElements > 1 ? 's' : ''})
          </div>
          <button onClick={resetFilters} className="text-xs font-medium text-emerald-700 hover:underline">
            Réinitialiser
          </button>
        </div>

        <div className="grid gap-3 sm:grid-cols-3">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={q}
              onChange={(e) => {
                setQ(e.target.value);
                setPage(0);
              }}
              placeholder="Nom, ville, adresse..."
              className="input-field !pl-9"
            />
          </div>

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
            value={type}
            onChange={(e) => {
              setType(e.target.value as StructureType | '');
              setPage(0);
            }}
            className="input-field"
          >
            <option value="">Écoles et Associations</option>
            <option value="SCHOOL">Établissements scolaires</option>
            <option value="ASSOCIATION">Associations partenaires</option>
          </select>
        </div>
      </section>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">{error}</div>
      )}

      {/* Liste */}
      {loading ? (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {[1, 2, 3].map((k) => (
            <div key={k} className="card animate-pulse space-y-3">
              <div className="h-36 rounded-lg bg-slate-200" />
              <div className="h-4 w-2/3 rounded bg-slate-200" />
              <div className="h-3 w-full rounded bg-slate-100" />
            </div>
          ))}
        </div>
      ) : structures.length === 0 ? (
        <div className="card py-12 text-center text-sm text-slate-500">
          Aucune école ni association validée ne correspond à vos critères pour le moment.
        </div>
      ) : (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {structures.map((s) => {
            const cover = coverImages[s.id];
            const mapsUrl = buildGoogleMapsOpenUrl(buildGoogleMapsQuery(s));
            return (
              <article key={s.id} className="card flex flex-col justify-between space-y-4 overflow-hidden">
                <div className="space-y-3">
                  <Link
                    to={`/structures/${s.id}`}
                    className="-mx-5 -mt-5 mb-2 block h-40 overflow-hidden border-b border-slate-100 bg-slate-100"
                  >
                    {cover ? (
                      <img src={cover} alt={s.name} className="h-full w-full object-cover transition hover:scale-105" />
                    ) : (
                      <div className="flex h-full w-full flex-col items-center justify-center gap-1.5 text-slate-400">
                        {s.type === 'SCHOOL' ? <School className="h-9 w-9" /> : <Building2 className="h-9 w-9" />}
                        <span className="text-[11px]">{s.type === 'SCHOOL' ? 'Établissement scolaire' : 'Association'}</span>
                      </div>
                    )}
                  </Link>

                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1 rounded-md bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                      {s.type === 'SCHOOL' ? <School className="h-3 w-3 text-emerald-600" /> : <Building2 className="h-3 w-3 text-emerald-600" />}
                      {s.type === 'SCHOOL' ? 'École' : 'Association'}
                    </span>
                    <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                      <CheckCircle2 className="h-3 w-3" />
                      Vérifiée
                    </span>
                  </div>

                  <Link to={`/structures/${s.id}`} className="block text-base font-bold text-slate-900 hover:text-emerald-700">
                    {s.name}
                  </Link>

                  <div className="space-y-1 text-xs text-slate-600">
                    <div className="flex items-start gap-1.5">
                      <MapPin className="mt-0.5 h-3.5 w-3.5 shrink-0 text-emerald-600" />
                      <div>
                        {s.address && <p className="font-medium text-slate-700">{s.address}</p>}
                        <p className="text-slate-500">
                          {s.city}
                          {s.province ? ` (${s.province})` : ''} • {s.region}
                        </p>
                      </div>
                    </div>
                  </div>

                  {s.description && <p className="line-clamp-3 text-xs text-slate-600">{s.description}</p>}
                </div>

                <div className="flex items-center gap-2 border-t border-slate-100 pt-3">
                  <Link to={`/structures/${s.id}`} className="btn-primary flex-1 !py-1.5 !text-xs">
                    Voir la fiche & carte
                  </Link>
                  <a
                    href={mapsUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="btn-secondary !px-2.5 !py-1.5 !text-xs"
                    title="Voir sur Google Maps"
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    Maps
                  </a>
                </div>
              </article>
            );
          })}
        </div>
      )}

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
