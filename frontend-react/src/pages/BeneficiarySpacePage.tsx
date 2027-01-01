import React, { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { AlertTriangle, Building2, CheckCircle2, ClipboardCheck, Loader2, PlusCircle, School, XCircle } from 'lucide-react';
import { authApi, logisticsApi, mediaApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { StatusBadge } from '../components/StatusBadge';
import { StructureMediaManager } from '../components/StructureMediaManager';
import { ImagePickerField } from '../components/ImagePickerField';
import { PaginationBar } from '../components/PaginationBar';
import {
  MOROCCAN_REGIONS,
  type CategoryResponse,
  type DistributionResponse,
  type NeedResponse,
  type PriorityLevel,
  type StructureType,
} from '../types';

export const BeneficiarySpacePage: React.FC = () => {
  const { user, refreshProfile } = useAuth();
  const toast = useToast();
  const [searchParams] = useSearchParams();
  const structure = user?.structure;
  const isApproved = structure?.validationStatus === 'APPROVED';

  const initialTab =
    (searchParams.get('tab') as 'needs' | 'publish' | 'receptions' | 'structure') || 'needs';
  const [tab, setTab] = useState<'needs' | 'publish' | 'receptions' | 'structure'>(initialTab);

  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [myNeeds, setMyNeeds] = useState<NeedResponse[]>([]);
  const [needsPage, setNeedsPage] = useState(0);
  const [needsSize, setNeedsSize] = useState(5);
  const [needsTotal, setNeedsTotal] = useState(0);
  const [needsTotalPages, setNeedsTotalPages] = useState(0);

  const [needImages, setNeedImages] = useState<Record<string, string | null>>({});
  const [distributions, setDistributions] = useState<DistributionResponse[]>([]);
  const [distPage, setDistPage] = useState(0);
  const [distSize, setDistSize] = useState(5);
  const [distTotal, setDistTotal] = useState(0);
  const [distTotalPages, setDistTotalPages] = useState(0);
  const [syncing, setSyncing] = useState(false);

  // Publish Need form
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [requiredQuantity, setRequiredQuantity] = useState(30);
  const [priority, setPriority] = useState<PriorityLevel>('MEDIUM');
  const [region, setRegion] = useState<string>(structure?.region || MOROCCAN_REGIONS[8]);
  const [province, setProvince] = useState(structure?.province || '');
  const [city, setCity] = useState(structure?.city || '');
  const [acceptsFinancial, setAcceptsFinancial] = useState(true);
  const [targetAmount, setTargetAmount] = useState<number>(3000);
  const [needImage, setNeedImage] = useState<File | null>(null);
  const [publishing, setPublishing] = useState(false);

  // Structure edit state
  const [structName, setStructName] = useState(structure?.name || '');
  const [structType, setStructType] = useState<StructureType>(structure?.type || 'SCHOOL');
  const [structRegion, setStructRegion] = useState<string>(structure?.region || MOROCCAN_REGIONS[8]);
  const [structProvince, setStructProvince] = useState(structure?.province || '');
  const [structCity, setStructCity] = useState(structure?.city || '');
  const [structAddress, setStructAddress] = useState(structure?.address || '');
  const [structDesc, setStructDesc] = useState(structure?.description || '');
  const [savingStructure, setSavingStructure] = useState(false);

  // Confirmation reception inline state
  const [confirmingId, setConfirmingId] = useState<string | null>(null);
  const [receivedQty, setReceivedQty] = useState<number>(1);
  const [confirmComment, setConfirmComment] = useState('');
  const [confirmingBusy, setConfirmingBusy] = useState(false);

  useEffect(() => {
    if (structure) {
      setStructName(structure.name);
      setStructType(structure.type);
      setStructRegion(structure.region);
      setStructProvince(structure.province || '');
      setStructCity(structure.city);
      setStructAddress(structure.address || '');
      setStructDesc(structure.description || '');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [structure?.id]);

  const loadBase = useCallback(async () => {
    try {
      await refreshProfile();
      const cats = await needsApi.listCategories();
      setCategories(cats);
      if (cats.length > 0) {
        setCategoryId((prev) => prev || cats[0].id);
      }
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [refreshProfile, toast]);

  const loadNeeds = useCallback(async () => {
    if (!structure?.id) return;
    try {
      const res = await needsApi.search({ structureId: structure.id, page: needsPage, size: needsSize });
      setMyNeeds(res.content);
      setNeedsTotal(res.totalElements);
      setNeedsTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [structure?.id, needsPage, needsSize, toast]);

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

  const loadAll = useCallback(async () => {
    await Promise.all([loadBase(), loadNeeds(), loadDistributions()]);
  }, [loadBase, loadNeeds, loadDistributions]);

  useEffect(() => {
    loadBase();
  }, [loadBase]);

  useEffect(() => {
    loadNeeds();
  }, [loadNeeds]);

  useEffect(() => {
    loadDistributions();
  }, [loadDistributions]);

  useEffect(() => {
    const missing = myNeeds.map((n) => n.id).filter((id) => !(id in needImages));
    if (missing.length === 0) return;
    let active = true;
    Promise.all(
      missing.map(async (id) => {
        try {
          const files = await mediaApi.listForNeed(id);
          return [id, files[0] ? mediaApi.publicFileUrl(files[0].id) : null] as const;
        } catch {
          return [id, null] as const;
        }
      })
    ).then((entries) => {
      if (active) setNeedImages((prev) => ({ ...prev, ...Object.fromEntries(entries) }));
    });
    return () => {
      active = false;
    };
  }, [myNeeds, needImages]);

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!needImage) {
      toast.error('Veuillez ajouter une image d’illustration pour votre besoin scolaire.');
      return;
    }
    setPublishing(true);
    try {
      const created = await needsApi.create({
        title,
        description: description || undefined,
        categoryId,
        requiredQuantity,
        acceptsFinancial,
        targetAmount: acceptsFinancial ? targetAmount : undefined,
        region,
        province: province || undefined,
        city,
        priority,
      });
      try {
        await mediaApi.uploadNeedImage(created.id, needImage);
        toast.success('Votre besoin scolaire et son image ont été publiés !');
      } catch {
        toast.info('Votre besoin a été publié, mais son image n’a pas pu être envoyée.');
      }
      setTitle('');
      setDescription('');
      setNeedImage(null);
      await loadAll();
      setTab('needs');
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setPublishing(false);
    }
  };

  const handleUpdateStructure = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingStructure(true);
    try {
      const updated = await authApi.updateMyStructure({
        name: structName,
        type: structType,
        region: structRegion,
        province: structProvince || undefined,
        city: structCity,
        address: structAddress || undefined,
        description: structDesc || undefined,
      });
      await refreshProfile();
      if (updated.validationStatus === 'PENDING' && isApproved) {
        toast.info(
          'Modifications enregistrées. Suite au changement du nom ou du type officiel, votre structure repasse en validation.'
        );
      } else {
        toast.success('Les informations de votre établissement ont été mises à jour.');
      }
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setSavingStructure(false);
    }
  };

  const handleCancelNeed = async (need: NeedResponse) => {
    if (!window.confirm(`Annuler définitivement le besoin « ${need.title} » ?`)) {
      return;
    }
    try {
      await needsApi.cancel(need.id);
      toast.success('Le besoin a été annulé.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  };

  const handleConfirmReception = async (distId: string) => {
    setConfirmingBusy(true);
    try {
      await logisticsApi.confirmReception(distId, {
        receivedQuantity: receivedQty,
        comment: confirmComment || undefined,
      });
      setConfirmingId(null);
      setConfirmComment('');
      toast.success('Réception confirmée ! Merci pour votre retour.');
      await loadAll();
      setSyncing(true);
      window.setTimeout(() => loadAll(), 2000);
      window.setTimeout(() => {
        loadAll();
        setSyncing(false);
      }, 5000);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setConfirmingBusy(false);
    }
  };

  const satisfiedCount = myNeeds.filter((n) => n.status === 'SATISFIED').length;
  const pendingDistCount = distributions.filter((d) => !d.confirmed).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            Espace Structure — {structure?.name || 'Mon établissement'}
          </h1>
          <p className="text-xs text-slate-500">
            Publiez vos besoins illustrés, gérez vos justificatifs PDF et confirmez la réception des dons livrés.
          </p>
        </div>

        <div className="flex flex-wrap gap-1.5 rounded-xl bg-slate-200/70 p-1 text-xs font-medium">
          <button
            onClick={() => setTab('needs')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'needs' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <School className="h-3.5 w-3.5" />
            Mes Besoins ({needsTotal})
          </button>
          <button
            onClick={() => setTab('publish')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'publish' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <PlusCircle className="h-3.5 w-3.5" />
            Publier un besoin
          </button>
          <button
            onClick={() => setTab('receptions')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'receptions' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <ClipboardCheck className="h-3.5 w-3.5" />
            Livraisons
            {pendingDistCount > 0 && (
              <span className="rounded-full bg-amber-500 px-1.5 py-0.5 text-[10px] font-bold text-white">
                {pendingDistCount}
              </span>
            )}
          </button>
          <button
            onClick={() => setTab('structure')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'structure' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Building2 className="h-3.5 w-3.5" />
            Ma structure & Documents
          </button>
        </div>
      </div>

      {structure?.validationStatus === 'PENDING' && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-900">
          <div className="flex items-start gap-3">
            <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
            <div>
              <p className="font-bold">Dossier en attente de validation administrative</p>
              <p className="mt-0.5">
                Vérifiez que vous avez bien déposé au moins un justificatif PDF dans l’onglet{' '}
                <strong>Ma structure & Documents</strong>. Dès validation, vous pourrez publier vos besoins.
              </p>
            </div>
          </div>
          {tab !== 'structure' && (
            <button onClick={() => setTab('structure')} className="btn-secondary shrink-0 !py-1.5 !text-xs">
              Vérifier mes PDF
            </button>
          )}
        </div>
      )}

      {structure?.validationStatus === 'REJECTED' && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-rose-300 bg-rose-50 p-4 text-xs text-rose-900">
          <div className="flex items-start gap-3">
            <XCircle className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
            <div>
              <p className="font-bold">Dossier refusé par l’administration</p>
              <p className="mt-0.5">
                Motif : {structure.rejectionReason || 'Justificatif non conforme'}. Déposez un nouveau justificatif PDF
                pour soumettre à nouveau votre dossier.
              </p>
            </div>
          </div>
          {tab !== 'structure' && (
            <button onClick={() => setTab('structure')} className="btn-secondary shrink-0 !py-1.5 !text-xs">
              Corriger mon dossier
            </button>
          )}
        </div>
      )}

      {syncing && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs font-medium text-emerald-900">
          <Loader2 className="h-4 w-4 animate-spin text-emerald-600" />
          Actualisation automatique de vos indicateurs de couverture…
        </div>
      )}

      {/* Personal Dashboard KPIs */}
      <div className="grid grid-cols-3 gap-4">
        <div className="card">
          <p className="text-xs text-slate-500">Besoins publiés</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{needsTotal}</p>
        </div>
        <div className="card">
          <p className="text-xs text-slate-500">Demandes satisfaites (page)</p>
          <p className="mt-1 text-2xl font-bold text-emerald-700">{satisfiedCount}</p>
        </div>
        <div className="card">
          <p className="text-xs text-slate-500">Livraisons affectées</p>
          <p className="mt-1 text-2xl font-bold text-indigo-700">{distTotal}</p>
        </div>
      </div>

      {/* TAB 1 : MY NEEDS */}
      {tab === 'needs' && (
        <div className="card space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-bold text-slate-900">Suivi de mes besoins publiés</h2>
            {isApproved && (
              <button onClick={() => setTab('publish')} className="btn-primary !py-1.5 !text-xs">
                <PlusCircle className="h-3.5 w-3.5" />
                Nouveau besoin
              </button>
            )}
          </div>
          {myNeeds.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
              Aucun besoin publié pour le moment.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-500">
                  <tr>
                    <th className="py-2 pr-3">Besoin</th>
                    <th className="py-2 pr-3">Catégorie</th>
                    <th className="py-2 pr-3">Couverture matérielle</th>
                    <th className="py-2 pr-3">Collecté PayPal</th>
                    <th className="py-2 pr-3">Statut</th>
                    <th className="py-2 pr-3">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {myNeeds.map((n) => {
                    const canCancel =
                      n.status === 'OPEN' && n.coveredQuantity === 0 && Number(n.collectedAmount) === 0;
                    return (
                      <tr key={n.id}>
                        <td className="py-2.5 pr-3">
                          <div className="flex items-center gap-2.5">
                            {needImages[n.id] && (
                              <img
                                src={needImages[n.id]!}
                                alt={n.title}
                                className="h-10 w-12 shrink-0 rounded-lg border border-slate-200 object-cover"
                              />
                            )}
                            <span className="font-semibold text-slate-800">{n.title}</span>
                          </div>
                        </td>
                        <td className="py-2.5 pr-3">{n.categoryName}</td>
                        <td className="py-2.5 pr-3">
                          {n.coveredQuantity} / {n.requiredQuantity} u.
                        </td>
                        <td className="py-2.5 pr-3">
                          {n.acceptsFinancial ? `${n.collectedAmount} / ${n.targetAmount} MAD` : 'Non activé'}
                        </td>
                        <td className="py-2.5 pr-3">
                          <StatusBadge value={n.status} />
                        </td>
                        <td className="py-2.5 pr-3">
                          {canCancel ? (
                            <button
                              onClick={() => handleCancelNeed(n)}
                              className="text-rose-600 hover:underline"
                            >
                              Annuler
                            </button>
                          ) : (
                            <span className="text-slate-400">—</span>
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
        </div>
      )}

      {/* TAB 2 : PUBLISH NEED (IMAGE EXEMPLE OBLIGATOIRE) */}
      {tab === 'publish' && (
        <form onSubmit={handlePublish} className="card max-w-2xl space-y-4">
          <div>
            <h2 className="text-base font-bold text-slate-900">Publier un nouveau besoin scolaire</h2>
            <p className="text-xs text-slate-500">
              Ajoutez une image d’exemple du matériel recherché pour aider les donateurs à visualiser votre demande.
            </p>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Titre de la demande *</label>
              <input
                type="text"
                required
                disabled={!isApproved}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                className="input-field"
                placeholder="Ex : 40 kits de fournitures CE2"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Catégorie *</label>
              <select
                required
                disabled={!isApproved}
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
                className="input-field"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Quantité requise *</label>
              <input
                type="number"
                required
                min={1}
                disabled={!isApproved}
                value={requiredQuantity}
                onChange={(e) => setRequiredQuantity(Number(e.target.value))}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Niveau de priorité *</label>
              <select
                disabled={!isApproved}
                value={priority}
                onChange={(e) => setPriority(e.target.value as PriorityLevel)}
                className="input-field"
              >
                <option value="LOW">Basse</option>
                <option value="MEDIUM">Moyenne</option>
                <option value="HIGH">Haute</option>
                <option value="URGENT">Urgente</option>
              </select>
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Région *</label>
              <select
                disabled={!isApproved}
                value={region}
                onChange={(e) => setRegion(e.target.value)}
                className="input-field"
              >
                {MOROCCAN_REGIONS.map((r) => (
                  <option key={r} value={r}>
                    {r}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Province</label>
              <input
                type="text"
                disabled={!isApproved}
                value={province}
                onChange={(e) => setProvince(e.target.value)}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Ville *</label>
              <input
                type="text"
                required
                disabled={!isApproved}
                value={city}
                onChange={(e) => setCity(e.target.value)}
                className="input-field"
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Description détaillée</label>
            <textarea
              rows={3}
              disabled={!isApproved}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="input-field"
              placeholder="Niveau scolaire concerné, spécifications du matériel souhaité..."
            />
          </div>

          <ImagePickerField
            label="Image d’exemple / illustration du besoin"
            helperText="Photo d’illustration du matériel attendu (JPEG, PNG ou WebP — 5 Mo max)"
            required
            disabled={!isApproved || publishing}
            file={needImage}
            onChange={setNeedImage}
          />

          <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5">
            <label className="inline-flex items-center gap-2 text-xs font-semibold text-slate-800">
              <input
                type="checkbox"
                disabled={!isApproved}
                checked={acceptsFinancial}
                onChange={(e) => setAcceptsFinancial(e.target.checked)}
                className="h-4 w-4 rounded border-slate-300 text-emerald-600"
              />
              Autoriser également les dons financiers en ligne via PayPal
            </label>
            {acceptsFinancial && (
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Montant cible estimé (en MAD) *
                </label>
                <input
                  type="number"
                  required
                  min={10}
                  disabled={!isApproved}
                  value={targetAmount}
                  onChange={(e) => setTargetAmount(Number(e.target.value))}
                  className="input-field"
                />
              </div>
            )}
          </div>

          <button type="submit" disabled={!isApproved || publishing || !needImage} className="btn-primary">
            {publishing && <Loader2 className="h-4 w-4 animate-spin" />}
            {publishing ? 'Publication en cours…' : 'Publier le besoin'}
          </button>
        </form>
      )}

      {/* TAB 3 : DISTRIBUTIONS & RECEPTION CONFIRMATION */}
      {tab === 'receptions' && (
        <div className="card space-y-4">
          <h2 className="text-base font-bold text-slate-900">
            Dons affectés à votre établissement & Confirmation de réception
          </h2>
          {distributions.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
              Aucune livraison n’est encore affectée à votre établissement.
            </div>
          ) : (
            <div className="space-y-3">
              {distributions.map((d) => (
                <div
                  key={d.id}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 p-4 sm:flex-row sm:items-center"
                >
                  <div className="space-y-1 text-xs">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-bold text-slate-900">
                        Lot de {d.allocatedQuantity} unité(s) allouées
                      </span>
                      <StatusBadge value={d.sourceType} />
                    </div>
                    <p className="text-slate-500">
                      Affecté le {new Date(d.distributionDate).toLocaleDateString('fr-FR')}
                    </p>
                    {d.confirmed && d.confirmation && (
                      <p className="inline-flex items-center gap-1 font-medium text-emerald-700">
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        Réception confirmée ({d.confirmation.receivedQuantity} u.) —{' '}
                        {d.confirmation.comment || 'Matériel conforme'}
                      </p>
                    )}
                  </div>

                  <div>
                    {d.confirmed ? (
                      <StatusBadge value="DISTRIBUTED" />
                    ) : confirmingId === d.id ? (
                      <div className="flex flex-wrap items-center gap-2">
                        <input
                          type="number"
                          min={1}
                          max={d.allocatedQuantity}
                          value={receivedQty}
                          onChange={(e) => setReceivedQty(Number(e.target.value))}
                          className="input-field !w-20 !py-1 !text-xs"
                          title="Quantité réellement reçue"
                        />
                        <input
                          type="text"
                          value={confirmComment}
                          onChange={(e) => setConfirmComment(e.target.value)}
                          placeholder="Remarque..."
                          className="input-field !w-40 !py-1 !text-xs"
                        />
                        <button
                          disabled={confirmingBusy}
                          onClick={() => handleConfirmReception(d.id)}
                          className="btn-primary !px-3 !py-1 !text-xs"
                        >
                          {confirmingBusy && <Loader2 className="h-3 w-3 animate-spin" />}
                          Valider
                        </button>
                        <button
                          onClick={() => setConfirmingId(null)}
                          className="btn-secondary !px-2.5 !py-1 !text-xs"
                        >
                          Annuler
                        </button>
                      </div>
                    ) : (
                      <button
                        onClick={() => {
                          setConfirmingId(d.id);
                          setReceivedQty(d.allocatedQuantity);
                        }}
                        className="btn-primary !py-1.5 !text-xs"
                      >
                        Confirmer la réception
                      </button>
                    )}
                  </div>
                </div>
              ))}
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
      )}

      {/* TAB 4 : STRUCTURE PROFILE & GRIDFS MEDIA */}
      {tab === 'structure' && structure && (
        <div className="grid gap-6 lg:grid-cols-12">
          <form onSubmit={handleUpdateStructure} className="card space-y-4 lg:col-span-5">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Informations de l’établissement</h2>
              <StatusBadge value={structure.validationStatus} />
            </div>

            <div className="rounded-lg border border-slate-200 bg-slate-50 p-3 text-[11px] text-slate-600">
              Vous pouvez mettre à jour librement l’adresse, la ville, la région et la description. Modifier le{' '}
              <strong>nom officiel</strong> ou le <strong>type</strong> d’une structure déjà validée déclenche une
              revalidation par l’administrateur.
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Nom de l’établissement *</label>
              <input
                type="text"
                required
                value={structName}
                onChange={(e) => setStructName(e.target.value)}
                className="input-field"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Type de structure *</label>
              <select
                value={structType}
                onChange={(e) => setStructType(e.target.value as StructureType)}
                className="input-field"
              >
                <option value="SCHOOL">Établissement scolaire</option>
                <option value="ASSOCIATION">Association partenaire</option>
              </select>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Région *</label>
                <select
                  value={structRegion}
                  onChange={(e) => setStructRegion(e.target.value)}
                  className="input-field"
                >
                  {MOROCCAN_REGIONS.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Province</label>
                <input
                  type="text"
                  value={structProvince}
                  onChange={(e) => setStructProvince(e.target.value)}
                  className="input-field"
                />
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Ville / Commune *</label>
                <input
                  type="text"
                  required
                  value={structCity}
                  onChange={(e) => setStructCity(e.target.value)}
                  className="input-field"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Adresse</label>
                <input
                  type="text"
                  value={structAddress}
                  onChange={(e) => setStructAddress(e.target.value)}
                  className="input-field"
                />
              </div>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Présentation de la structure</label>
              <textarea
                rows={3}
                value={structDesc}
                onChange={(e) => setStructDesc(e.target.value)}
                className="input-field"
                placeholder="Décrivez votre école ou association, le nombre d’élèves accompagnés..."
              />
            </div>

            <button type="submit" disabled={savingStructure} className="btn-primary w-full">
              {savingStructure && <Loader2 className="h-4 w-4 animate-spin" />}
              {savingStructure ? 'Enregistrement…' : 'Enregistrer les modifications'}
            </button>
          </form>

          <div className="card space-y-4 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Justificatifs PDF & Galerie photos</h2>
            <StructureMediaManager
              structureId={structure.id}
              editable
              onMutated={refreshProfile}
            />
          </div>
        </div>
      )}
    </div>
  );
};
