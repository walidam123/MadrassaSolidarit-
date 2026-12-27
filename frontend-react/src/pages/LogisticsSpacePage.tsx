import React, { useCallback, useEffect, useState } from 'react';
import { BarChart3, CalendarClock, Check, PackageCheck, Send, X } from 'lucide-react';
import { adminApi, analyticsApi, donationsApi, logisticsApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { StatusBadge } from '../components/StatusBadge';
import { AnalyticsCharts } from '../components/AnalyticsCharts';
import type {
  CollectionResponse,
  DashboardResponse,
  DistributionResponse,
  MaterialDonationResponse,
  NeedResponse,
  StructureResponse,
} from '../types';

export const LogisticsSpacePage: React.FC = () => {
  const [tab, setTab] = useState<'donations' | 'collections' | 'distributions' | 'dashboard'>('donations');
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  const [materialDonations, setMaterialDonations] = useState<MaterialDonationResponse[]>([]);
  const [acceptedQuantities, setAcceptedQuantities] = useState<Record<string, number>>({});
  const [collections, setCollections] = useState<CollectionResponse[]>([]);
  const [distributions, setDistributions] = useState<DistributionResponse[]>([]);
  const [approvedStructures, setApprovedStructures] = useState<StructureResponse[]>([]);
  const [openNeeds, setOpenNeeds] = useState<NeedResponse[]>([]);
  const [dashboard, setDashboard] = useState<DashboardResponse | null>(null);

  // Plan Collection state (CU-20)
  const [colTitle, setColTitle] = useState('');
  const [colDate, setColDate] = useState(() => new Date(Date.now() + 86400000).toISOString().slice(0, 16));
  const [colZone, setColZone] = useState('');
  const [selectedDonationIds, setSelectedDonationIds] = useState<string[]>([]);

  // Create Distribution state (CU-21)
  const [distSourceType, setDistSourceType] = useState<'MATERIAL_DONATION' | 'PAYPAL_FUNDS'>('MATERIAL_DONATION');
  const [distDonationId, setDistDonationId] = useState('');
  const [distStructureId, setDistStructureId] = useState('');
  const [distNeedId, setDistNeedId] = useState('');
  const [distQty, setDistQty] = useState(10);

  const loadAll = useCallback(async () => {
    try {
      const [mats, cols, dists, structs, needsPage, dash] = await Promise.all([
        donationsApi.listMaterialDonations({ size: 50 }),
        logisticsApi.listCollections({ size: 30 }),
        logisticsApi.listDistributions({ size: 30 }),
        adminApi.listStructures({ status: 'APPROVED', size: 50 }),
        needsApi.search({ size: 50 }),
        analyticsApi.dashboard().catch(() => null),
      ]);
      setMaterialDonations(mats.content);
      const initQtys: Record<string, number> = {};
      mats.content.forEach((m) => {
        initQtys[m.id] = m.proposedQuantity;
      });
      setAcceptedQuantities((prev) => ({ ...initQtys, ...prev }));
      setCollections(cols.content);
      setDistributions(dists.content);
      setApprovedStructures(structs.content);
      if (structs.content.length > 0 && !distStructureId) {
        setDistStructureId(structs.content[0].id);
      }
      setOpenNeeds(needsPage.content.filter((n) => n.status === 'OPEN' || n.status === 'PARTIALLY_COVERED'));
      setDashboard(dash);
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  }, [distStructureId]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleAcceptDonation = async (id: string) => {
    setFeedback(null);
    try {
      await donationsApi.acceptMaterial(id, acceptedQuantities[id] || 1);
      setFeedback({ type: 'ok', text: 'Don matériel accepté (événement Kafka donation.material.updated émis).' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleRejectDonation = async (id: string) => {
    setFeedback(null);
    try {
      await donationsApi.rejectMaterial(id);
      setFeedback({ type: 'ok', text: 'Proposition de don matériel refusée.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const toggleSelectForCollection = (id: string) => {
    setSelectedDonationIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const handlePlanCollection = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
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
      setFeedback({ type: 'ok', text: 'Opération de collecte planifiée ! Les dons sélectionnés sont passés à IN_COLLECTION.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleCollectionTransition = async (id: string, action: 'start' | 'complete' | 'cancel') => {
    setFeedback(null);
    try {
      if (action === 'start') await logisticsApi.startCollection(id);
      if (action === 'complete') await logisticsApi.completeCollection(id);
      if (action === 'cancel') await logisticsApi.cancelCollection(id);
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleCreateDistribution = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      await logisticsApi.createDistribution({
        donationId: distDonationId,
        needId: distNeedId || null,
        beneficiaryStructureId: distStructureId,
        allocatedQuantity: distQty,
        sourceType: distSourceType,
      });
      setFeedback({ type: 'ok', text: 'Distribution affectée à la structure bénéficiaire.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const acceptedDonations = materialDonations.filter((m) => m.status === 'ACCEPTED');
  const distributableDonations = materialDonations.filter(
    (m) => m.status === 'ACCEPTED' || m.status === 'IN_COLLECTION'
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Pilotage Logistique (Collecte & Distribution)</h1>
          <p className="text-xs text-slate-500">
            Validez les dons matériels, planifiez les tournées de collecte et affectez les lots aux écoles.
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
          </button>
          <button
            onClick={() => setTab('collections')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'collections' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <CalendarClock className="h-3.5 w-3.5" />
            Collectes ({collections.length})
          </button>
          <button
            onClick={() => setTab('distributions')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'distributions' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Send className="h-3.5 w-3.5" />
            Affectations ({distributions.length})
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

      {feedback && (
        <div
          className={`rounded-xl border p-4 text-sm ${
            feedback.type === 'ok'
              ? 'border-emerald-200 bg-emerald-50 text-emerald-900'
              : 'border-rose-200 bg-rose-50 text-rose-800'
          }`}
        >
          {feedback.text}
        </div>
      )}

      {/* TAB 1 : EXAMINE & VALIDATE MATERIAL DONATIONS (CU-19 / RG-02) */}
      {tab === 'donations' && (
        <div className="card space-y-4">
          <h2 className="text-base font-bold text-slate-900">
            Examiner et valider les propositions de dons matériels (RG-02)
          </h2>
          {materialDonations.length === 0 ? (
            <p className="text-xs text-slate-500">Aucun don matériel enregistré.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-500">
                  <tr>
                    <th className="py-2 pr-3">Lot proposé</th>
                    <th className="py-2 pr-3">Ville</th>
                    <th className="py-2 pr-3">Qté proposée</th>
                    <th className="py-2 pr-3">Statut</th>
                    <th className="py-2 pr-3">Validation (Qté acceptée ≤ proposée)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {materialDonations.map((m) => (
                    <tr key={m.id}>
                      <td className="py-2.5 pr-3 font-medium text-slate-800">{m.description}</td>
                      <td className="py-2.5 pr-3">{m.pickupCity}</td>
                      <td className="py-2.5 pr-3">{m.proposedQuantity}</td>
                      <td className="py-2.5 pr-3">
                        <StatusBadge value={m.status} />
                      </td>
                      <td className="py-2.5 pr-3">
                        {m.status === 'PROPOSED' ? (
                          <div className="flex items-center gap-2">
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
                              onClick={() => handleAcceptDonation(m.id)}
                              className="btn-primary !px-2.5 !py-1 !text-xs"
                            >
                              <Check className="h-3.5 w-3.5" />
                              Accepter
                            </button>
                            <button
                              onClick={() => handleRejectDonation(m.id)}
                              className="btn-secondary !px-2.5 !py-1 !text-xs !text-rose-600"
                            >
                              <X className="h-3.5 w-3.5" />
                              Refuser
                            </button>
                          </div>
                        ) : (
                          <span className="text-slate-500">
                            Qté retenue : <strong>{m.acceptedQuantity ?? '—'}</strong>
                          </span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* TAB 2 : PLAN & TRACK COLLECTIONS (CU-20 / RF-22) */}
      {tab === 'collections' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <form onSubmit={handlePlanCollection} className="card space-y-4 lg:col-span-5">
            <h2 className="text-base font-bold text-slate-900">Planifier une opération de collecte</h2>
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
                Dons matériels au statut <code>ACCEPTED</code> à regrouper *
              </label>
              {acceptedDonations.length === 0 ? (
                <p className="rounded-lg bg-slate-50 p-2.5 text-xs text-slate-500">
                  Aucun don au statut ACCEPTED disponible. Acceptez d’abord une proposition dans l’onglet Dons.
                </p>
              ) : (
                <div className="max-h-40 space-y-1.5 overflow-y-auto rounded-lg border border-slate-200 p-2.5 text-xs">
                  {acceptedDonations.map((d) => (
                    <label key={d.id} className="flex cursor-pointer items-center gap-2">
                      <input
                        type="checkbox"
                        checked={selectedDonationIds.includes(d.id)}
                        onChange={() => toggleSelectForCollection(d.id)}
                        className="rounded border-slate-300 text-emerald-600"
                      />
                      <span>
                        {d.description} ({d.acceptedQuantity} u. — {d.pickupCity})
                      </span>
                    </label>
                  ))}
                </div>
              )}
            </div>
            <button type="submit" disabled={selectedDonationIds.length === 0} className="btn-primary w-full">
              Créer la collecte ({selectedDonationIds.length} don(s))
            </button>
          </form>

          <div className="card space-y-3 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Opérations de collecte planifiées</h2>
            {collections.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune opération de collecte.</p>
            ) : (
              <div className="space-y-3">
                {collections.map((c) => (
                  <div
                    key={c.id}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-3.5 text-xs"
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <span className="font-bold text-slate-900">{c.title}</span>
                        <StatusBadge value={c.status} />
                      </div>
                      <p className="text-slate-500">
                        Zone : {c.pickupZone} • Prévue le {new Date(c.scheduledDate).toLocaleString('fr-FR')} •{' '}
                        {c.donationIds.length} don(s)
                      </p>
                    </div>
                    <div className="flex gap-1.5">
                      {c.status === 'PLANNED' && (
                        <button
                          onClick={() => handleCollectionTransition(c.id, 'start')}
                          className="btn-secondary !px-2.5 !py-1 !text-xs"
                        >
                          Démarrer
                        </button>
                      )}
                      {(c.status === 'PLANNED' || c.status === 'IN_PROGRESS') && (
                        <>
                          <button
                            onClick={() => handleCollectionTransition(c.id, 'complete')}
                            className="btn-primary !px-2.5 !py-1 !text-xs"
                          >
                            Terminer
                          </button>
                          <button
                            onClick={() => handleCollectionTransition(c.id, 'cancel')}
                            className="btn-secondary !px-2.5 !py-1 !text-xs !text-rose-600"
                          >
                            Annuler
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 3 : ALLOCATE DISTRIBUTIONS (CU-21 / CU-22) */}
      {tab === 'distributions' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <form onSubmit={handleCreateDistribution} className="card space-y-4 lg:col-span-5">
            <h2 className="text-base font-bold text-slate-900">Affecter un lot à une structure bénéficiaire</h2>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Origine du lot *</label>
              <select
                value={distSourceType}
                onChange={(e) => setDistSourceType(e.target.value as 'MATERIAL_DONATION' | 'PAYPAL_FUNDS')}
                className="input-field"
              >
                <option value="MATERIAL_DONATION">Don matériel collecté</option>
                <option value="PAYPAL_FUNDS">Matériel acquis via fonds PayPal</option>
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Don source (UUID) *</label>
              {distributableDonations.length > 0 && distSourceType === 'MATERIAL_DONATION' ? (
                <select
                  required
                  value={distDonationId}
                  onChange={(e) => setDistDonationId(e.target.value)}
                  className="input-field"
                >
                  <option value="">-- Sélectionner un don matériel --</option>
                  {distributableDonations.map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.description} ({d.acceptedQuantity} u. — {d.pickupCity})
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  type="text"
                  required
                  value={distDonationId}
                  onChange={(e) => setDistDonationId(e.target.value)}
                  className="input-field"
                  placeholder="UUID du don ou de la transaction PayPal"
                />
              )}
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">
                Structure bénéficiaire validée *
              </label>
              <select
                required
                value={distStructureId}
                onChange={(e) => setDistStructureId(e.target.value)}
                className="input-field"
              >
                <option value="">-- Sélectionner une structure APPROVED --</option>
                {approvedStructures.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name} ({s.city})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Besoin ouvert ciblé (optionnel)</label>
              <select value={distNeedId} onChange={(e) => setDistNeedId(e.target.value)} className="input-field">
                <option value="">-- Aucun besoin spécifique --</option>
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
              <label className="mb-1 block text-xs font-medium text-slate-700">Quantité allouée *</label>
              <input
                type="number"
                required
                min={1}
                value={distQty}
                onChange={(e) => setDistQty(Number(e.target.value))}
                className="input-field"
              />
            </div>

            <button type="submit" disabled={!distDonationId || !distStructureId} className="btn-primary w-full">
              Enregistrer l’affectation
            </button>
          </form>

          <div className="card space-y-3 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Suivi des distributions jusqu’à réception</h2>
            {distributions.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune distribution enregistrée.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Date</th>
                      <th className="py-2 pr-3">Source</th>
                      <th className="py-2 pr-3">Qté allouée</th>
                      <th className="py-2 pr-3">Réception bénéficiaire</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {distributions.map((d) => (
                      <tr key={d.id}>
                        <td className="py-2.5 pr-3">{new Date(d.distributionDate).toLocaleDateString('fr-FR')}</td>
                        <td className="py-2.5 pr-3">{d.sourceType}</td>
                        <td className="py-2.5 pr-3 font-semibold">{d.allocatedQuantity} u.</td>
                        <td className="py-2.5 pr-3">
                          {d.confirmed && d.confirmation ? (
                            <span className="font-medium text-emerald-700">
                              Confirmée ({d.confirmation.receivedQuantity} u.)
                            </span>
                          ) : (
                            <StatusBadge value="PENDING" />
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 4 : OPERATIONAL DASHBOARD (CU-24) */}
      {tab === 'dashboard' &&
        (dashboard ? (
          <AnalyticsCharts data={dashboard} />
        ) : (
          <div className="card text-xs text-slate-500">Chargement des indicateurs opérationnels...</div>
        ))}
    </div>
  );
};
