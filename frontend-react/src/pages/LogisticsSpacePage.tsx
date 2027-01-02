import React, { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, BarChart3, CalendarClock, Check, CheckCircle2, Loader2, PackageCheck, Send, X } from 'lucide-react';
import { adminApi, analyticsApi, donationsApi, logisticsApi, mediaApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useToast } from '../context/ToastContext';
import { StatusBadge } from '../components/StatusBadge';
import { AnalyticsCharts } from '../components/AnalyticsCharts';
import { PaginationBar } from '../components/PaginationBar';
import {
  DELIVERY_ISSUE_LABELS,
  type CollectionResponse,
  type DashboardResponse,
  type DistributionResponse,
  type MaterialDonationResponse,
  type MaterialDonationStatus,
  type NeedResponse,
  type StructureResponse,
} from '../types';

const PIPELINE_STEPS: Array<{ key: string; label: string }> = [
  { key: 'PROPOSED', label: 'Proposé' },
  { key: 'ACCEPTED', label: 'Accepté' },
  { key: 'IN_COLLECTION', label: 'En collecte' },
  { key: 'COLLECTED', label: 'Collecté' },
  { key: 'DISTRIBUTED', label: 'Distribué' },
];

function stepIndex(status: string): number {
  return PIPELINE_STEPS.findIndex((s) => s.key === status);
}

export const LogisticsSpacePage: React.FC = () => {
  const toast = useToast();
  const [tab, setTab] = useState<'donations' | 'collections' | 'distributions' | 'dashboard'>('donations');
  const [busyId, setBusyId] = useState<string | null>(null);

  const [materialDonations, setMaterialDonations] = useState<MaterialDonationResponse[]>([]);
  const [donPage, setDonPage] = useState(0);
  const [donSize, setDonSize] = useState(5);
  const [donTotal, setDonTotal] = useState(0);
  const [donTotalPages, setDonTotalPages] = useState(0);
  const [donStatusFilter, setDonStatusFilter] = useState<MaterialDonationStatus | ''>('');
  const [proposedCount, setProposedCount] = useState(0);

  // Listes ciblees pour les formulaires de collecte (ACCEPTED) et d'affectation (COLLECTED)
  const [acceptedDonations, setAcceptedDonations] = useState<MaterialDonationResponse[]>([]);
  const [collectedDonations, setCollectedDonations] = useState<MaterialDonationResponse[]>([]);
  const [extraDonationsById, setExtraDonationsById] = useState<Record<string, MaterialDonationResponse>>({});

  const [donationImages, setDonationImages] = useState<Record<string, string | null>>({});
  const [acceptedQuantities, setAcceptedQuantities] = useState<Record<string, number>>({});

  const [collections, setCollections] = useState<CollectionResponse[]>([]);
  const [colPage, setColPage] = useState(0);
  const [colSize, setColSize] = useState(5);
  const [colTotal, setColTotal] = useState(0);
  const [colTotalPages, setColTotalPages] = useState(0);

  const [distributions, setDistributions] = useState<DistributionResponse[]>([]);
  const [distPage, setDistPage] = useState(0);
  const [distSize, setDistSize] = useState(5);
  const [distTotal, setDistTotal] = useState(0);
  const [distTotalPages, setDistTotalPages] = useState(0);

  const [approvedStructures, setApprovedStructures] = useState<StructureResponse[]>([]);
  const [openNeeds, setOpenNeeds] = useState<NeedResponse[]>([]);
  const [dashboard, setDashboard] = useState<DashboardResponse | null>(null);

  // Plan Collection state
  const [colTitle, setColTitle] = useState('');
  const [colDate, setColDate] = useState(() => new Date(Date.now() + 86400000).toISOString().slice(0, 16));
  const [colZone, setColZone] = useState('');
  const [selectedDonationIds, setSelectedDonationIds] = useState<string[]>([]);

  // Create Distribution state (uniquement dons materiels COLLECTED avec stock restant > 0)
  const [distDonationId, setDistDonationId] = useState('');
  const [distStructureId, setDistStructureId] = useState('');
  const [distNeedId, setDistNeedId] = useState('');
  const [distQty, setDistQty] = useState(1);

  // Traitement des anomalies signalees par les structures beneficiaires
  const [resolvingDistId, setResolvingDistId] = useState<string | null>(null);
  const [resolutionNote, setResolutionNote] = useState('');

  const loadMaterialDonations = useCallback(async () => {
    try {
      const res = await donationsApi.listMaterialDonations({
        status: donStatusFilter,
        page: donPage,
        size: donSize,
      });
      setMaterialDonations(res.content);
      setDonTotal(res.totalElements);
      setDonTotalPages(res.totalPages);
      const initQtys: Record<string, number> = {};
      res.content.forEach((m) => {
        initQtys[m.id] = m.proposedQuantity;
      });
      setAcceptedQuantities((prev) => ({ ...initQtys, ...prev }));
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [donStatusFilter, donPage, donSize, toast]);

  const loadCollections = useCallback(async () => {
    try {
      const res = await logisticsApi.listCollections({ page: colPage, size: colSize });
      setCollections(res.content);
      setColTotal(res.totalElements);
      setColTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [colPage, colSize, toast]);

  const loadDistributions = useCallback(async () => {
    try {
      const res = await logisticsApi.listDistributions({ page: distPage, size: distSize });
      setDistributions(res.content);
      setDistTotal(res.totalElements);
      setDistTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [distPage, distSize, toast]);

  const loadReferenceData = useCallback(async () => {
    try {
      const [proposedRes, acceptedRes, collectedRes, structs, needsPage, dash] = await Promise.all([
        donationsApi.listMaterialDonations({ status: 'PROPOSED', page: 0, size: 1 }),
        donationsApi.listMaterialDonations({ status: 'ACCEPTED', page: 0, size: 50 }),
        donationsApi.listMaterialDonations({ status: 'COLLECTED', page: 0, size: 50 }),
        adminApi.listStructures({ status: 'APPROVED', size: 60 }),
        needsApi.search({ size: 60 }),
        analyticsApi.dashboard().catch(() => null),
      ]);
      setProposedCount(proposedRes.totalElements);
      setAcceptedDonations(acceptedRes.content);
      setCollectedDonations(collectedRes.content);
      setApprovedStructures(structs.content);
      if (structs.content.length > 0) {
        setDistStructureId((prev) => prev || structs.content[0].id);
      }
      setOpenNeeds(needsPage.content.filter((n) => n.status === 'OPEN' || n.status === 'PARTIALLY_COVERED'));
      setDashboard(dash);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [toast]);

  const loadAll = useCallback(async () => {
    setExtraDonationsById({});
    await Promise.all([loadMaterialDonations(), loadCollections(), loadDistributions(), loadReferenceData()]);
  }, [loadMaterialDonations, loadCollections, loadDistributions, loadReferenceData]);

  useEffect(() => {
    loadReferenceData();
  }, [loadReferenceData]);

  useEffect(() => {
    loadMaterialDonations();
  }, [loadMaterialDonations]);

  useEffect(() => {
    loadCollections();
  }, [loadCollections]);

  useEffect(() => {
    loadDistributions();
  }, [loadDistributions]);

  const donationById: Record<string, MaterialDonationResponse> = {
    ...extraDonationsById,
    ...Object.fromEntries(acceptedDonations.map((d) => [d.id, d])),
    ...Object.fromEntries(collectedDonations.map((d) => [d.id, d])),
    ...Object.fromEntries(materialDonations.map((d) => [d.id, d])),
  };

  // Resout a la demande les dons references par les collectes / distributions de la page courante
  useEffect(() => {
    const referencedIds = Array.from(
      new Set([
        ...collections.flatMap((c) => c.donationIds),
        ...distributions.map((d) => d.donationId),
      ])
    ).filter((id) => Boolean(id) && !(id in donationById));
    if (referencedIds.length === 0) return;
    let active = true;
    Promise.all(
      referencedIds.map(async (id) => {
        try {
          const item = await donationsApi.getMaterialDonationById(id);
          return [id, item] as const;
        } catch {
          return null;
        }
      })
    ).then((results) => {
      if (!active) return;
      const found = results.filter((r): r is readonly [string, MaterialDonationResponse] => r !== null);
      if (found.length > 0) {
        setExtraDonationsById((prev) => ({ ...prev, ...Object.fromEntries(found) }));
      }
    });
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [collections, distributions, materialDonations, acceptedDonations, collectedDonations]);

  // Charger les photos des dons materiels visibles sur la page courante
  useEffect(() => {
    const visibleIds = Array.from(
      new Set([
        ...materialDonations.map((m) => m.id),
        ...acceptedDonations.map((m) => m.id),
        ...collectedDonations.map((m) => m.id),
        ...distributions.map((d) => d.donationId),
      ])
    );
    const missing = visibleIds.filter((id) => Boolean(id) && !(id in donationImages));
    if (missing.length === 0) return;
    let active = true;
    Promise.all(
      missing.map(async (id) => {
        try {
          const files = await mediaApi.listForDonation(id);
          return [id, files[0] ? mediaApi.publicFileUrl(files[0].id) : null] as const;
        } catch {
          return [id, null] as const;
        }
      })
    ).then((entries) => {
      if (active) setDonationImages((prev) => ({ ...prev, ...Object.fromEntries(entries) }));
    });
    return () => {
      active = false;
    };
  }, [materialDonations, acceptedDonations, collectedDonations, distributions, donationImages]);

  const structureById = Object.fromEntries(approvedStructures.map((s) => [s.id, s]));

  const findCollectionForDonation = (donationId: string) =>
    collections.find((c) => c.status !== 'CANCELLED' && c.donationIds.includes(donationId));

  const distributableDonations = collectedDonations.filter(
    (m) => m.status === 'COLLECTED' && m.remainingQuantity > 0
  );
  const selectedDistDonation = distributableDonations.find((d) => d.id === distDonationId) || null;
  const openIssuesCount = distributions.filter((d) => d.issue && !d.issue.resolved).length;

  const handleResolveIssue = async (distId: string) => {
    setBusyId(distId);
    try {
      await logisticsApi.resolveDeliveryIssue(distId, resolutionNote.trim() || undefined);
      setResolvingDistId(null);
      setResolutionNote('');
      toast.success('Anomalie marquée comme prise en charge et réponse envoyée à l’établissement.');
      await loadDistributions();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  // Quand l'utilisateur choisit un don source a affecter, ajuste le max et pre-selectionne le besoin lie si present
  const handleSelectDistDonation = (id: string) => {
    setDistDonationId(id);
    const don = distributableDonations.find((d) => d.id === id);
    if (!don) return;
    setDistQty(don.remainingQuantity);
    if (don.needId) {
      const linkedNeed = openNeeds.find((n) => n.id === don.needId);
      if (linkedNeed) {
        setDistStructureId(linkedNeed.beneficiaryStructureId);
        setDistNeedId(linkedNeed.id);
      }
    }
  };

  const handleAcceptDonation = async (id: string) => {
    setBusyId(id);
    try {
      await donationsApi.acceptMaterial(id, acceptedQuantities[id] || 1);
      toast.success('Don matériel accepté ! Vous pouvez maintenant l’inclure dans une collecte.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleRejectDonation = async (m: MaterialDonationResponse) => {
    if (!window.confirm(`Refuser la proposition « ${m.description} » ?`)) return;
    setBusyId(m.id);
    try {
      await donationsApi.rejectMaterial(m.id);
      toast.success('Proposition de don refusée.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const toggleSelectForCollection = (id: string) => {
    setSelectedDonationIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handlePlanCollection = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusyId('plan-col');
    try {
      await logisticsApi.planCollection({
        title: colTitle,
        scheduledDate: colDate.length === 16 ? `${colDate}:00` : colDate,
        pickupZone: colZone,
        donationIds: selectedDonationIds,
      });
      setColTitle('');
      setColZone('');
      setSelectedDonationIds([]);
      toast.success('Collecte planifiée ! Les dons sélectionnés sont maintenant en cours de collecte.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
      // Resynchronise immediatement l'UI avec l'etat reel du backend en cas d'erreur reseau/conflit
      await loadAll();
    } finally {
      setBusyId(null);
    }
  };

  const handleCollectionTransition = async (c: CollectionResponse, action: 'start' | 'complete' | 'cancel') => {
    if (
      action === 'cancel' &&
      !window.confirm(`Annuler la collecte « ${c.title} » ? Ses dons reviendront au statut Accepté.`)
    ) {
      return;
    }
    setBusyId(c.id);
    try {
      if (action === 'start') {
        await logisticsApi.startCollection(c.id);
        toast.success('Collecte démarrée.');
      } else if (action === 'complete') {
        await logisticsApi.completeCollection(c.id);
        toast.success('Collecte terminée ! Les dons collectés sont désormais disponibles pour affectation.');
      } else if (action === 'cancel') {
        await logisticsApi.cancelCollection(c.id);
        toast.info('Collecte annulée. Les dons ont été remis à disposition.');
      }
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleCreateDistribution = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedDistDonation) {
      toast.error('Veuillez sélectionner un don collecté disposant encore de stock.');
      return;
    }
    if (distQty < 1 || distQty > selectedDistDonation.remainingQuantity) {
      toast.error(`La quantité doit être comprise entre 1 et ${selectedDistDonation.remainingQuantity}.`);
      return;
    }
    setBusyId('dist-create');
    try {
      await logisticsApi.createDistribution({
        donationId: distDonationId,
        needId: distNeedId || null,
        beneficiaryStructureId: distStructureId,
        allocatedQuantity: distQty,
        sourceType: 'MATERIAL_DONATION',
      });
      toast.success(`Affectation de ${distQty} unité(s) enregistrée et déduite du stock.`);
      setDistDonationId('');
      setDistNeedId('');
      setDistQty(1);
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Pilotage Logistique</h1>
          <p className="text-xs text-slate-500">
            Circuit complet : <strong>Accepter</strong> → <strong>Collecter</strong> → <strong>Affecter le stock</strong> →{' '}
            <strong>Suivre la réception</strong>.
          </p>
        </div>

        <div className="flex flex-wrap gap-1.5 rounded-xl bg-slate-200/70 p-1 text-xs font-medium">
          <button
            onClick={() => setTab('donations')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'donations' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <PackageCheck className="h-3.5 w-3.5" />
            Dons matériels
            {proposedCount > 0 && (
              <span className="rounded-full bg-indigo-600 px-1.5 py-0.5 text-[10px] font-bold text-white">
                {proposedCount}
              </span>
            )}
          </button>
          <button
            onClick={() => setTab('collections')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'collections' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <CalendarClock className="h-3.5 w-3.5" />
            Collectes ({colTotal})
          </button>
          <button
            onClick={() => setTab('distributions')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'distributions' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Send className="h-3.5 w-3.5" />
            Affectations ({distributableDonations.length} dispo)
            {openIssuesCount > 0 && (
              <span
                className="rounded-full bg-rose-600 px-1.5 py-0.5 text-[10px] font-bold text-white"
                title="Anomalies de livraison signalées"
              >
                {openIssuesCount} !
              </span>
            )}
          </button>
          <button
            onClick={() => setTab('dashboard')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'dashboard' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <BarChart3 className="h-3.5 w-3.5" />
            Tableau de bord
          </button>
        </div>
      </div>

      {/* TAB 1 : EXAMINE & TRACK MATERIAL DONATIONS */}
      {tab === 'donations' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">Propositions et suivi du stock matériel</h2>
            <select
              value={donStatusFilter}
              onChange={(e) => {
                setDonStatusFilter(e.target.value as MaterialDonationStatus | '');
                setDonPage(0);
              }}
              className="input-field !w-48 !py-1.5 !text-xs"
            >
              <option value="">Tous les statuts</option>
              <option value="PROPOSED">Proposés</option>
              <option value="ACCEPTED">Acceptés</option>
              <option value="IN_COLLECTION">En collecte</option>
              <option value="COLLECTED">Collectés</option>
              <option value="DISTRIBUTED">Distribués</option>
              <option value="REJECTED">Refusés</option>
            </select>
          </div>
          {materialDonations.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
              Aucun don matériel ne correspond à ce filtre pour le moment.
            </div>
          ) : (
            <div className="space-y-3">
              {materialDonations.map((m) => {
                const idx = stepIndex(m.status);
                const imgUrl = donationImages[m.id];
                return (
                  <div
                    key={m.id}
                    className="flex flex-col gap-4 rounded-xl border border-slate-200 p-4 lg:flex-row lg:items-center lg:justify-between"
                  >
                    <div className="flex items-start gap-3">
                      {imgUrl ? (
                        <a href={imgUrl} target="_blank" rel="noreferrer" className="shrink-0">
                          <img
                            src={imgUrl}
                            alt={m.description}
                            className="h-16 w-20 rounded-lg border border-slate-200 object-cover"
                          />
                        </a>
                      ) : (
                        <div className="flex h-16 w-20 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-[10px] text-slate-400">
                          Sans photo
                        </div>
                      )}

                      <div className="space-y-1.5 text-xs">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-bold text-slate-900">{m.description}</span>
                          <StatusBadge value={m.status} />
                          <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] text-slate-600">
                            {m.condition === 'NEW' ? 'Neuf' : 'Bon état'} • {m.pickupCity}
                          </span>
                        </div>

                        <div className="flex flex-wrap gap-3 text-[11px] text-slate-600">
                          <span>Proposé : <strong>{m.proposedQuantity} u.</strong></span>
                          {m.acceptedQuantity != null && (
                            <>
                              <span>Accepté : <strong>{m.acceptedQuantity} u.</strong></span>
                              <span>Alloué : <strong>{m.allocatedQuantity} u.</strong></span>
                              <span className="font-semibold text-emerald-700">
                                Stock restant : {m.remainingQuantity} u.
                              </span>
                              <span>Confirmé reçu : <strong>{m.deliveredQuantity} u.</strong></span>
                            </>
                          )}
                        </div>

                        {/* Frise de progression */}
                        {m.status !== 'REJECTED' && (
                          <div className="flex flex-wrap items-center gap-1 pt-1">
                            {PIPELINE_STEPS.map((st, i) => (
                              <React.Fragment key={st.key}>
                                <span
                                  className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                                    i <= idx
                                      ? 'bg-emerald-600 text-white'
                                      : 'bg-slate-100 text-slate-400'
                                  }`}
                                >
                                  {st.label}
                                </span>
                                {i < PIPELINE_STEPS.length - 1 && (
                                  <span className="text-[10px] text-slate-300">→</span>
                                )}
                              </React.Fragment>
                            ))}
                          </div>
                        )}
                      </div>
                    </div>

                    <div className="shrink-0">
                      {m.status === 'PROPOSED' && (
                        <div className="flex flex-wrap items-center gap-2">
                          <label className="text-[11px] text-slate-500">Qté retenue :</label>
                          <input
                            type="number"
                            min={1}
                            max={m.proposedQuantity}
                            value={acceptedQuantities[m.id] ?? m.proposedQuantity}
                            onChange={(e) =>
                              setAcceptedQuantities((prev) => ({
                                ...prev,
                                [m.id]: Number(e.target.value),
                              }))
                            }
                            className="input-field !w-20 !py-1 !text-xs"
                          />
                          <button
                            disabled={busyId === m.id}
                            onClick={() => handleAcceptDonation(m.id)}
                            className="btn-primary !px-3 !py-1.5 !text-xs"
                          >
                            {busyId === m.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Check className="h-3.5 w-3.5" />}
                            Accepter
                          </button>
                          <button
                            disabled={busyId === m.id}
                            onClick={() => handleRejectDonation(m)}
                            className="btn-secondary !px-3 !py-1.5 !text-xs !text-rose-600"
                          >
                            <X className="h-3.5 w-3.5" />
                            Refuser
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
          <PaginationBar
            page={donPage}
            size={donSize}
            totalElements={donTotal}
            totalPages={donTotalPages}
            onPageChange={setDonPage}
            onSizeChange={(next) => {
              setDonSize(next);
              setDonPage(0);
            }}
          />
        </div>
      )}

      {/* TAB 2 : PLAN & TRACK COLLECTIONS */}
      {tab === 'collections' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <form onSubmit={handlePlanCollection} className="card space-y-4 lg:col-span-5">
            <h2 className="text-base font-bold text-slate-900">Planifier une tournée de collecte</h2>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Intitulé de la tournée *</label>
              <input
                type="text"
                required
                value={colTitle}
                onChange={(e) => setColTitle(e.target.value)}
                className="input-field"
                placeholder="Tournée Grand Agadir #1"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Date & heure prévues *</label>
              <input
                type="datetime-local"
                required
                value={colDate}
                onChange={(e) => setColDate(e.target.value)}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Zone / Point de collecte *</label>
              <input
                type="text"
                required
                value={colZone}
                onChange={(e) => setColZone(e.target.value)}
                className="input-field"
                placeholder="Agadir Centre - Entrepôt Solidaire"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">
                Dons acceptés à collecter ({acceptedDonations.length} disponible{acceptedDonations.length > 1 ? 's' : ''}) *
              </label>
              {acceptedDonations.length === 0 ? (
                <p className="rounded-lg bg-slate-50 p-3 text-xs text-slate-500">
                  Aucun don prêt à être collecté. Acceptez d’abord une proposition dans l’onglet Dons matériels.
                </p>
              ) : (
                <div className="max-h-48 space-y-1.5 overflow-y-auto rounded-lg border border-slate-200 p-2.5 text-xs">
                  {acceptedDonations.map((d) => (
                    <label key={d.id} className="flex cursor-pointer items-center gap-2 rounded p-1 hover:bg-slate-50">
                      <input
                        type="checkbox"
                        checked={selectedDonationIds.includes(d.id)}
                        onChange={() => toggleSelectForCollection(d.id)}
                        className="rounded border-slate-300 text-emerald-600"
                      />
                      {donationImages[d.id] && (
                        <img
                          src={donationImages[d.id]!}
                          alt={d.description}
                          className="h-7 w-9 rounded object-cover"
                        />
                      )}
                      <span>
                        <strong>{d.description}</strong> ({d.acceptedQuantity} u. — {d.pickupCity})
                      </span>
                    </label>
                  ))}
                </div>
              )}
            </div>
            <button
              type="submit"
              disabled={selectedDonationIds.length === 0 || busyId === 'plan-col'}
              className="btn-primary w-full"
            >
              {busyId === 'plan-col' && <Loader2 className="h-4 w-4 animate-spin" />}
              Planifier la collecte ({selectedDonationIds.length} don{selectedDonationIds.length > 1 ? 's' : ''})
            </button>
          </form>

          <div className="card space-y-3 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Suivi des opérations de collecte</h2>
            {collections.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
                Aucune opération de collecte planifiée pour le moment.
              </div>
            ) : (
              <div className="space-y-3">
                {collections.map((c) => (
                  <div key={c.id} className="space-y-2.5 rounded-xl border border-slate-200 p-4 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="space-y-1">
                        <div className="flex items-center gap-2">
                          <span className="text-sm font-bold text-slate-900">{c.title}</span>
                          <StatusBadge value={c.status} />
                        </div>
                        <p className="text-slate-500">
                          Zone : {c.pickupZone} • Prévue le {new Date(c.scheduledDate).toLocaleString('fr-FR')}
                        </p>
                      </div>
                      <div className="flex gap-1.5">
                        {c.status === 'PLANNED' && (
                          <button
                            disabled={busyId === c.id}
                            onClick={() => handleCollectionTransition(c, 'start')}
                            className="btn-secondary !px-2.5 !py-1 !text-xs"
                          >
                            Démarrer
                          </button>
                        )}
                        {(c.status === 'PLANNED' || c.status === 'IN_PROGRESS') && (
                          <>
                            <button
                              disabled={busyId === c.id}
                              onClick={() => handleCollectionTransition(c, 'complete')}
                              className="btn-primary !px-2.5 !py-1 !text-xs"
                            >
                              {busyId === c.id && <Loader2 className="h-3 w-3 animate-spin" />}
                              Terminer la collecte
                            </button>
                            <button
                              disabled={busyId === c.id}
                              onClick={() => handleCollectionTransition(c, 'cancel')}
                              className="btn-secondary !px-2.5 !py-1 !text-xs !text-rose-600"
                            >
                              Annuler
                            </button>
                          </>
                        )}
                      </div>
                    </div>

                    {/* Liste synchronisee des dons rattaches a cette collecte */}
                    <div className="rounded-lg bg-slate-50 p-2.5">
                      <p className="mb-1.5 text-[11px] font-semibold text-slate-600">
                        Dons inclus ({c.donationIds.length}) :
                      </p>
                      <div className="space-y-1">
                        {c.donationIds.map((did) => {
                          const d = donationById[did];
                          return (
                            <div key={did} className="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                              <span className="font-medium text-slate-800">
                                {d ? `${d.description} (${d.pickupCity})` : `Don #${did.slice(0, 8)}`}
                              </span>
                              {d && (
                                <div className="flex items-center gap-2">
                                  <span className="text-slate-500">
                                    Reste {d.remainingQuantity} / {d.acceptedQuantity ?? d.proposedQuantity} u.
                                  </span>
                                  <StatusBadge value={d.status} />
                                </div>
                              )}
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
            <PaginationBar
              page={colPage}
              size={colSize}
              totalElements={colTotal}
              totalPages={colTotalPages}
              onPageChange={setColPage}
              onSizeChange={(next) => {
                setColSize(next);
                setColPage(0);
              }}
            />
          </div>
        </div>
      )}

      {/* TAB 3 : ALLOCATE DISTRIBUTIONS (UNIQUEMENT DONS COLLECTES AVEC STOCK RESTANT) */}
      {tab === 'distributions' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <form onSubmit={handleCreateDistribution} className="card space-y-4 lg:col-span-5">
            <div>
              <h2 className="text-base font-bold text-slate-900">Affecter un stock collecté à une école</h2>
              <p className="text-xs text-slate-500">
                Seuls les dons matériels <strong>déjà collectés</strong> disposant encore d’unités en stock peuvent être
                affectés.
              </p>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Don matériel collecté *</label>
              {distributableDonations.length === 0 ? (
                <div className="rounded-xl border border-dashed border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
                  Aucun don collecté avec stock disponible. Terminez d’abord une collecte dans l’onglet{' '}
                  <strong>Collectes</strong>.
                </div>
              ) : (
                <select
                  required
                  value={distDonationId}
                  onChange={(e) => handleSelectDistDonation(e.target.value)}
                  className="input-field"
                >
                  <option value="">-- Sélectionner un don collecté --</option>
                  {distributableDonations.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.description} — reste {d.remainingQuantity} / {d.acceptedQuantity} u. ({d.pickupCity})
                    </option>
                  ))}
                </select>
              )}
            </div>

            {selectedDistDonation && (
              <div className="flex items-center gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-3 text-xs">
                {donationImages[selectedDistDonation.id] && (
                  <img
                    src={donationImages[selectedDistDonation.id]!}
                    alt={selectedDistDonation.description}
                    className="h-12 w-14 shrink-0 rounded-lg object-cover"
                  />
                )}
                <div>
                  <p className="font-bold text-emerald-950">{selectedDistDonation.description}</p>
                  <p className="text-emerald-800">
                    Disponible en stock : <strong>{selectedDistDonation.remainingQuantity} unité(s)</strong> sur{' '}
                    {selectedDistDonation.acceptedQuantity} collectées
                  </p>
                </div>
              </div>
            )}

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Établissement destinataire *</label>
              <select
                required
                value={distStructureId}
                onChange={(e) => {
                  setDistStructureId(e.target.value);
                  setDistNeedId('');
                }}
                className="input-field"
              >
                <option value="">-- Sélectionner un établissement validé --</option>
                {approvedStructures.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name} ({s.city})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Besoin ciblé (optionnel)</label>
              <select value={distNeedId} onChange={(e) => setDistNeedId(e.target.value)} className="input-field">
                <option value="">-- Affectation directe à l’établissement --</option>
                {openNeeds
                  .filter((n) => !distStructureId || n.beneficiaryStructureId === distStructureId)
                  .map((n) => (
                    <option key={n.id} value={n.id}>
                      {n.title} (manque {n.remainingQuantity} u.)
                    </option>
                  ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">
                Quantité à affecter *{' '}
                {selectedDistDonation && (
                  <span className="font-normal text-emerald-700">
                    (max {selectedDistDonation.remainingQuantity} u.)
                  </span>
                )}
              </label>
              <input
                type="number"
                required
                min={1}
                max={selectedDistDonation?.remainingQuantity ?? 1}
                disabled={!selectedDistDonation}
                value={distQty}
                onChange={(e) => setDistQty(Number(e.target.value))}
                className="input-field"
              />
            </div>

            <button
              type="submit"
              disabled={!selectedDistDonation || !distStructureId || busyId === 'dist-create'}
              className="btn-primary w-full"
            >
              {busyId === 'dist-create' && <Loader2 className="h-4 w-4 animate-spin" />}
              Enregistrer l’affectation
            </button>
          </form>

          <div className="card space-y-3 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Suivi des distributions jusqu’à réception</h2>
            {openIssuesCount > 0 && (
              <div className="flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-900">
                <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-rose-600" />
                <div>
                  <p className="font-bold">
                    {openIssuesCount} anomalie{openIssuesCount > 1 ? 's' : ''} de livraison signalée
                    {openIssuesCount > 1 ? 's' : ''} par des établissements bénéficiaires
                  </p>
                  <p className="mt-0.5 text-[11px] text-rose-800">
                    Consultez le motif ci-dessous et répondez pour informer l’établissement de la prise en charge.
                  </p>
                </div>
              </div>
            )}
            {distributions.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
                Aucune distribution affectée pour le moment.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Date</th>
                      <th className="py-2 pr-3">Don & Collecte</th>
                      <th className="py-2 pr-3">Établissement</th>
                      <th className="py-2 pr-3">Alloué</th>
                      <th className="py-2 pr-3">Réception</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {distributions.map((d) => {
                      const don = donationById[d.donationId];
                      const col = findCollectionForDonation(d.donationId);
                      const struct = structureById[d.beneficiaryStructureId];
                      const img = donationImages[d.donationId];
                      return (
                        <tr key={d.id}>
                          <td className="whitespace-nowrap py-2.5 pr-3 text-slate-500">
                            {new Date(d.distributionDate).toLocaleDateString('fr-FR')}
                          </td>
                          <td className="py-2.5 pr-3">
                            <div className="flex items-center gap-2">
                              {img && (
                                <img src={img} alt="" className="h-8 w-10 shrink-0 rounded object-cover" />
                              )}
                              <div>
                                <p className="font-semibold text-slate-800">
                                  {d.donationDescription || (don ? don.description : `Don #${d.donationId.slice(0, 8)}`)}
                                </p>
                                {(d.collectionTitle || col) && (
                                  <p className="text-[11px] text-slate-500">
                                    Collecte : {d.collectionTitle || col?.title}
                                  </p>
                                )}
                              </div>
                            </div>
                          </td>
                          <td className="py-2.5 pr-3 font-medium text-slate-700">
                            {struct ? `${struct.name} (${struct.city})` : `#${d.beneficiaryStructureId.slice(0, 8)}`}
                          </td>
                          <td className="whitespace-nowrap py-2.5 pr-3 font-semibold">{d.allocatedQuantity} u.</td>
                          <td className="py-2.5 pr-3">
                            {d.confirmed && d.confirmation ? (
                              <span className="inline-flex items-center gap-1 font-medium text-emerald-700">
                                <CheckCircle2 className="h-3.5 w-3.5" />
                                Reçu ({d.confirmation.receivedQuantity} u.)
                              </span>
                            ) : d.issue && !d.issue.resolved ? (
                              <div className="space-y-1.5 rounded-lg border border-rose-200 bg-rose-50/90 p-2 text-[11px]">
                                <div className="flex items-center gap-1 font-bold text-rose-800">
                                  <AlertTriangle className="h-3.5 w-3.5 shrink-0 text-rose-600" />
                                  <span>{DELIVERY_ISSUE_LABELS[d.issue.type] || d.issue.type}</span>
                                </div>
                                <p className="text-rose-900">« {d.issue.comment} »</p>
                                {resolvingDistId === d.id ? (
                                  <div className="space-y-1.5 pt-1">
                                    <input
                                      type="text"
                                      value={resolutionNote}
                                      onChange={(e) => setResolutionNote(e.target.value)}
                                      placeholder="Réponse / action entreprise..."
                                      className="input-field !py-1 !text-[11px]"
                                    />
                                    <div className="flex gap-1">
                                      <button
                                        type="button"
                                        disabled={busyId === d.id}
                                        onClick={() => handleResolveIssue(d.id)}
                                        className="btn-primary !px-2 !py-1 !text-[11px]"
                                      >
                                        {busyId === d.id && <Loader2 className="h-3 w-3 animate-spin" />}
                                        Marquer traité
                                      </button>
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setResolvingDistId(null);
                                          setResolutionNote('');
                                        }}
                                        className="btn-secondary !px-2 !py-1 !text-[11px]"
                                      >
                                        Annuler
                                      </button>
                                    </div>
                                  </div>
                                ) : (
                                  <button
                                    type="button"
                                    onClick={() => {
                                      setResolvingDistId(d.id);
                                      setResolutionNote('');
                                    }}
                                    className="font-semibold text-rose-700 hover:underline"
                                  >
                                    Répondre & résoudre →
                                  </button>
                                )}
                              </div>
                            ) : (
                              <div className="space-y-1">
                                <StatusBadge value="IN_DELIVERY" />
                                {d.issue && d.issue.resolved && (
                                  <p className="text-[10px] font-medium text-emerald-700">
                                    Anomalie traitée : {d.issue.resolutionNote}
                                  </p>
                                )}
                              </div>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
            <PaginationBar
              page={distPage}
              size={distSize}
              totalElements={distTotal}
              totalPages={distTotalPages}
              onPageChange={setDistPage}
              onSizeChange={(next) => {
                setDistSize(next);
                setDistPage(0);
              }}
            />
          </div>
        </div>
      )}

      {/* TAB 4 : OPERATIONAL DASHBOARD */}
      {tab === 'dashboard' &&
        (dashboard ? (
          <AnalyticsCharts data={dashboard} />
        ) : (
          <div className="card flex items-center gap-2 text-xs text-slate-500">
            <Loader2 className="h-4 w-4 animate-spin text-emerald-600" />
            Chargement des indicateurs...
          </div>
        ))}
    </div>
  );
};
