import React, { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { PayPalButtons, PayPalScriptProvider } from '@paypal/react-paypal-js';
import { Building2, CreditCard, FileDown, History, Loader2, PackagePlus, Tag, UserCog } from 'lucide-react';
import { donationsApi, mediaApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useToast } from '../context/ToastContext';
import { StatusBadge } from '../components/StatusBadge';
import { ImagePickerField } from '../components/ImagePickerField';
import { PaginationBar } from '../components/PaginationBar';
import type {
  CategoryResponse,
  ItemCondition,
  MaterialDonationResponse,
  NeedResponse,
  PayPalDonationResponse,
} from '../types';

const PAYPAL_CLIENT_ID = import.meta.env.VITE_PAYPAL_CLIENT_ID || 'test';
const RATES_TO_MAD: Record<'EUR' | 'USD', number> = { EUR: 10.8, USD: 10.0 };
const PRESET_AMOUNTS = [10, 25, 50, 100];

export const DonorSpacePage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const toast = useToast();

  const rawTab = searchParams.get('tab');
  const initialTab: 'paypal' | 'material' | 'history' =
    rawTab === 'material' || rawTab === 'history' ? rawTab : 'paypal';
  const initialNeedId = searchParams.get('needId') || '';

  const [tab, setTab] = useState<'paypal' | 'material' | 'history'>(initialTab);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [openNeeds, setOpenNeeds] = useState<NeedResponse[]>([]);
  const [myMaterial, setMyMaterial] = useState<MaterialDonationResponse[]>([]);
  const [matPage, setMatPage] = useState(0);
  const [matSize, setMatSize] = useState(5);
  const [matTotal, setMatTotal] = useState(0);
  const [matTotalPages, setMatTotalPages] = useState(0);

  const [myPaypal, setMyPaypal] = useState<PayPalDonationResponse[]>([]);
  const [paypalPage, setPaypalPage] = useState(0);
  const [paypalSize, setPaypalSize] = useState(5);
  const [paypalTotal, setPaypalTotal] = useState(0);
  const [paypalTotalPages, setPaypalTotalPages] = useState(0);

  const [donationImages, setDonationImages] = useState<Record<string, string | null>>({});
  const [syncing, setSyncing] = useState(false);

  // PayPal form state
  const [paypalNeedId, setPaypalNeedId] = useState(initialNeedId);
  const [amount, setAmount] = useState<number>(25);
  const [currency, setCurrency] = useState<'EUR' | 'USD'>('EUR');
  const [paypalNotes, setPaypalNotes] = useState('');
  const [lastCompletedPaypal, setLastCompletedPaypal] = useState<PayPalDonationResponse | null>(null);

  // Material donation form state
  const [matNeedId, setMatNeedId] = useState(initialNeedId);
  const [matCategoryId, setMatCategoryId] = useState('');
  const [matCondition, setMatCondition] = useState<ItemCondition>('NEW');
  const [matQuantity, setMatQuantity] = useState(10);
  const [matCity, setMatCity] = useState('');
  const [matDesc, setMatDesc] = useState('');
  const [matNotes, setMatNotes] = useState('');
  const [matImage, setMatImage] = useState<File | null>(null);
  const [submittingMat, setSubmittingMat] = useState(false);

  const loadReferenceData = useCallback(async () => {
    try {
      const [cats, needsPage] = await Promise.all([
        needsApi.listCategories(),
        needsApi.search({ size: 50 }),
      ]);
      setCategories(cats);
      if (cats.length > 0) {
        setMatCategoryId((prev) => prev || cats[0].id);
      }
      setOpenNeeds(
        needsPage.content.filter((n) => n.status === 'OPEN' || n.status === 'PARTIALLY_COVERED')
      );
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [toast]);

  const loadMyMaterial = useCallback(async () => {
    try {
      const res = await donationsApi.myMaterialDonations(matPage, matSize);
      setMyMaterial(res.content);
      setMatTotal(res.totalElements);
      setMatTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [matPage, matSize, toast]);

  const loadMyPaypal = useCallback(async () => {
    try {
      const res = await donationsApi.myPayPalDonations(paypalPage, paypalSize);
      setMyPaypal(res.content);
      setPaypalTotal(res.totalElements);
      setPaypalTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [paypalPage, paypalSize, toast]);

  const loadData = useCallback(async () => {
    await Promise.all([loadReferenceData(), loadMyMaterial(), loadMyPaypal()]);
  }, [loadReferenceData, loadMyMaterial, loadMyPaypal]);

  useEffect(() => {
    loadReferenceData();
  }, [loadReferenceData]);

  useEffect(() => {
    loadMyMaterial();
  }, [loadMyMaterial]);

  useEffect(() => {
    loadMyPaypal();
  }, [loadMyPaypal]);

  // Charger les miniatures des dons materiels de l'historique
  useEffect(() => {
    const missing = myMaterial.map((m) => m.id).filter((id) => !(id in donationImages));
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
  }, [myMaterial, donationImages]);

  /** Rafraichit automatiquement les compteurs pendant quelques secondes apres un paiement ou une action asynchrone. */
  const triggerAsyncSync = () => {
    setSyncing(true);
    window.setTimeout(() => loadData(), 1500);
    window.setTimeout(() => loadData(), 4000);
    window.setTimeout(() => {
      loadData();
      setSyncing(false);
    }, 6500);
  };

  const financialNeeds = openNeeds.filter((n) => n.acceptsFinancial);
  const selectedMatNeed = openNeeds.find((n) => n.id === matNeedId) || null;
  const equivalentMad = (Number(amount || 0) * RATES_TO_MAD[currency]).toFixed(2);

  const handleProposeMaterial = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!matImage) {
      toast.error('Veuillez ajouter une photo du matériel que vous proposez.');
      return;
    }
    setSubmittingMat(true);
    try {
      const created = await donationsApi.proposeMaterial({
        needId: matNeedId || null,
        categoryId: matNeedId ? null : matCategoryId,
        description: matDesc,
        condition: matCondition,
        proposedQuantity: matQuantity,
        pickupCity: matCity,
        notes: matNotes || undefined,
      });
      try {
        await mediaApi.uploadDonationImage(created.id, matImage);
        toast.success('Votre proposition de don matériel et sa photo ont bien été enregistrées !');
      } catch {
        toast.info('Votre don a été enregistré, mais la photo n’a pas pu être envoyée. Vous pourrez réessayer.');
      }
      setMatDesc('');
      setMatNotes('');
      setMatImage(null);
      await loadData();
      setTab('history');
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setSubmittingMat(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Espace Donateur</h1>
          <p className="text-xs text-slate-500">
            Soutenez les écoles par don financier PayPal ou don matériel, et téléchargez vos reçus officiels.
          </p>
        </div>

        <div className="flex flex-wrap gap-1.5 rounded-xl bg-slate-200/70 p-1 text-xs font-medium">
          <button
            onClick={() => setTab('paypal')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'paypal' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <CreditCard className="h-3.5 w-3.5" />
            Don PayPal
          </button>
          <button
            onClick={() => setTab('material')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'material' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <PackagePlus className="h-3.5 w-3.5" />
            Don Matériel
          </button>
          <button
            onClick={() => setTab('history')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'history' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <History className="h-3.5 w-3.5" />
            Mes Contributions ({matTotal + paypalTotal})
          </button>
          <Link
            to="/account"
            className="inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-slate-600 hover:bg-white/60"
          >
            <UserCog className="h-3.5 w-3.5" />
            Mon Compte
          </Link>
        </div>
      </div>

      {syncing && (
        <div className="flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs font-medium text-emerald-900">
          <Loader2 className="h-4 w-4 animate-spin text-emerald-600" />
          Mise à jour automatique de votre don et de la progression du besoin en cours…
        </div>
      )}

      {/* TAB 1 : PAYPAL CHECKOUT */}
      {tab === 'paypal' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="card space-y-4 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">1. Choisir la destination et le montant</h2>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Destination du don</label>
              <select
                value={paypalNeedId}
                onChange={(e) => setPaypalNeedId(e.target.value)}
                className="input-field"
              >
                <option value="">Fonds solidaire général (don libre)</option>
                {financialNeeds.map((n) => (
                  <option key={n.id} value={n.id}>
                    {n.title}
                    {n.beneficiaryStructureName ? ` — ${n.beneficiaryStructureName}` : ''} ({n.city} • reste{' '}
                    {n.remainingAmount} MAD)
                  </option>
                ))}
              </select>
            </div>

            <div className="grid gap-3 sm:grid-cols-3">
              <div className="sm:col-span-2">
                <label className="mb-1 block text-xs font-medium text-slate-700">Montant du don *</label>
                <div className="mb-2 flex flex-wrap gap-2">
                  {PRESET_AMOUNTS.map((preset) => (
                    <button
                      key={preset}
                      type="button"
                      onClick={() => setAmount(preset)}
                      className={`rounded-lg border px-3 py-1 text-xs font-semibold ${
                        amount === preset
                          ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                          : 'border-slate-300 text-slate-700 hover:bg-slate-50'
                      }`}
                    >
                      {preset} {currency}
                    </button>
                  ))}
                </div>
                <input
                  type="number"
                  min={1}
                  step="0.5"
                  value={amount}
                  onChange={(e) => setAmount(Number(e.target.value))}
                  className="input-field"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Devise</label>
                <select
                  value={currency}
                  onChange={(e) => setCurrency(e.target.value as 'EUR' | 'USD')}
                  className="input-field"
                >
                  <option value="EUR">EUR (€)</option>
                  <option value="USD">USD ($)</option>
                </select>
                <p className="mt-2 rounded-lg bg-emerald-50 p-2 text-xs font-medium text-emerald-800">
                  ≈ {equivalentMad} MAD
                </p>
              </div>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Message d’encouragement (optionnel)</label>
              <input
                type="text"
                value={paypalNotes}
                onChange={(e) => setPaypalNotes(e.target.value)}
                className="input-field"
                placeholder="Un petit mot pour les élèves..."
              />
            </div>
          </div>

          <div className="card flex flex-col justify-between space-y-4 lg:col-span-5">
            <div className="space-y-3">
              <h2 className="text-base font-bold text-slate-900">2. Régler en toute sécurité avec PayPal</h2>
              <p className="text-xs text-slate-600">
                Aucune coordonnée bancaire n’est conservée par MadrassaSolidarité. Dès confirmation du paiement, votre
                reçu officiel PDF est généré automatiquement.
              </p>

              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <PayPalScriptProvider
                  key={currency}
                  options={{
                    clientId: PAYPAL_CLIENT_ID,
                    currency,
                    intent: 'capture',
                  }}
                >
                  <PayPalButtons
                    style={{ layout: 'vertical', shape: 'rect', label: 'donate' }}
                    disabled={!amount || amount < 1}
                    createOrder={async () => {
                      setLastCompletedPaypal(null);
                      try {
                        const order = await donationsApi.createPayPalOrder({
                          needId: paypalNeedId || null,
                          amount,
                          currency,
                          notes: paypalNotes || undefined,
                        });
                        return order.orderId;
                      } catch (err) {
                        toast.error(extractErrorMessage(err));
                        throw err;
                      }
                    }}
                    onApprove={async (data) => {
                      const loadingId = toast.loading('Validation de votre paiement en cours…');
                      try {
                        const completed = await donationsApi.capturePayPalOrder(data.orderID);
                        toast.dismiss(loadingId);
                        setLastCompletedPaypal(completed);
                        toast.success(
                          `Merci ! Votre don de ${completed.amount} ${completed.currency} est confirmé.`
                        );
                        await loadData();
                        triggerAsyncSync();
                      } catch (err) {
                        toast.dismiss(loadingId);
                        toast.error(extractErrorMessage(err));
                      }
                    }}
                    onError={() => {
                      toast.error('Le paiement PayPal n’a pas pu aboutir. Veuillez réessayer dans quelques instants.');
                    }}
                  />
                </PayPalScriptProvider>
              </div>

              {lastCompletedPaypal?.receiptId && (
                <button
                  onClick={() =>
                    donationsApi.downloadReceiptPdf(
                      lastCompletedPaypal.receiptId!,
                      lastCompletedPaypal.receiptNumber
                    )
                  }
                  className="btn-primary w-full"
                >
                  <FileDown className="h-4 w-4" />
                  Télécharger mon reçu PDF ({lastCompletedPaypal.receiptNumber})
                </button>
              )}
            </div>
          </div>
        </div>
      )}

      {/* TAB 2 : MATERIAL DONATION (CATEGORIE AUTO SI LIE A UN BESOIN + IMAGE OBLIGATOIRE) */}
      {tab === 'material' && (
        <form onSubmit={handleProposeMaterial} className="card max-w-2xl space-y-4">
          <div>
            <h2 className="text-base font-bold text-slate-900">Proposer un don de matériel scolaire</h2>
            <p className="text-xs text-slate-500">
              Répondez directement à un besoin d’une école ou proposez un don libre. Une photo du matériel est demandée
              pour faciliter la validation logistique.
            </p>
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Besoin ciblé (ou don libre)</label>
            <select value={matNeedId} onChange={(e) => setMatNeedId(e.target.value)} className="input-field">
              <option value="">Don libre (catégorie à choisir ci-dessous)</option>
              {openNeeds.map((n) => (
                <option key={n.id} value={n.id}>
                  {n.title} — {n.city} (manque {n.remainingQuantity} u.)
                </option>
              ))}
            </select>
          </div>

          {selectedMatNeed ? (
            <div className="space-y-1 rounded-xl border border-emerald-200 bg-emerald-50/70 p-3.5 text-xs text-emerald-950">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="font-bold">{selectedMatNeed.title}</span>
                <span className="inline-flex items-center gap-1 rounded-full bg-white px-2.5 py-0.5 font-semibold text-emerald-800 shadow-sm">
                  <Tag className="h-3 w-3" />
                  Catégorie : {selectedMatNeed.categoryName}
                </span>
              </div>
              <div className="flex flex-wrap items-center gap-3 text-emerald-800">
                {selectedMatNeed.beneficiaryStructureName && (
                  <span className="inline-flex items-center gap-1">
                    <Building2 className="h-3.5 w-3.5" />
                    {selectedMatNeed.beneficiaryStructureName}
                  </span>
                )}
                <span>• {selectedMatNeed.city}</span>
                <span>• Reste {selectedMatNeed.remainingQuantity} unité(s) à couvrir</span>
              </div>
            </div>
          ) : (
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Catégorie de matériel *</label>
              <select
                required
                value={matCategoryId}
                onChange={(e) => setMatCategoryId(e.target.value)}
                className="input-field"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="grid gap-3 sm:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">État du matériel *</label>
              <select
                value={matCondition}
                onChange={(e) => setMatCondition(e.target.value as ItemCondition)}
                className="input-field"
              >
                <option value="NEW">Neuf</option>
                <option value="GOOD_CONDITION">Bon état</option>
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Quantité proposée *</label>
              <input
                type="number"
                required
                min={1}
                value={matQuantity}
                onChange={(e) => setMatQuantity(Number(e.target.value))}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Ville de mise à disposition *</label>
              <input
                type="text"
                required
                value={matCity}
                onChange={(e) => setMatCity(e.target.value)}
                className="input-field"
                placeholder="Casablanca, Agadir..."
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Description du lot *</label>
            <textarea
              required
              rows={3}
              value={matDesc}
              onChange={(e) => setMatDesc(e.target.value)}
              className="input-field"
              placeholder="Ex : 25 cartables complets niveau primaire..."
            />
          </div>

          <ImagePickerField
            label="Photo du matériel proposé"
            helperText="Prenez une photo claire du lot (JPEG, PNG ou WebP — 5 Mo max)"
            required
            disabled={submittingMat}
            file={matImage}
            onChange={setMatImage}
          />

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Disponibilités / Remarques</label>
            <input
              type="text"
              value={matNotes}
              onChange={(e) => setMatNotes(e.target.value)}
              className="input-field"
              placeholder="Disponible en semaine après 17h..."
            />
          </div>

          <button type="submit" disabled={submittingMat || !matImage} className="btn-primary">
            {submittingMat && <Loader2 className="h-4 w-4 animate-spin" />}
            {submittingMat ? 'Envoi en cours…' : 'Soumettre ma proposition de don'}
          </button>
        </form>
      )}

      {/* TAB 3 : HISTORY & RECEIPTS */}
      {tab === 'history' && (
        <div className="space-y-6">
          <div className="card space-y-3">
            <h2 className="text-base font-bold text-slate-900">Mes dons financiers PayPal & Reçus PDF</h2>
            {myPaypal.length === 0 ? (
              <p className="text-xs text-slate-500">Aucun don financier enregistré pour le moment.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Date</th>
                      <th className="py-2 pr-3">Destination</th>
                      <th className="py-2 pr-3">Montant</th>
                      <th className="py-2 pr-3">Statut</th>
                      <th className="py-2 pr-3">Reçu PDF</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {myPaypal.map((p) => {
                      const dt = p.paidAt || p.createdAt;
                      return (
                        <tr key={p.id}>
                          <td className="py-2.5 pr-3 text-slate-500">
                            {dt ? new Date(dt).toLocaleDateString('fr-FR') : '—'}
                          </td>
                          <td className="py-2.5 pr-3">
                            {p.needTitle ? (
                              <>
                                <p className="font-medium text-slate-800">{p.needTitle}</p>
                                {p.beneficiaryName && (
                                  <p className="text-[11px] text-emerald-700">{p.beneficiaryName}</p>
                                )}
                              </>
                            ) : (
                              <span className="text-slate-600">Fonds solidaire général</span>
                            )}
                          </td>
                          <td className="py-2.5 pr-3 font-semibold">
                            {p.amount} {p.currency}
                            {p.equivalentMad && (
                              <span className="ml-1 font-normal text-slate-500">(≈ {p.equivalentMad} MAD)</span>
                            )}
                          </td>
                          <td className="py-2.5 pr-3">
                            <StatusBadge value={p.status} />
                          </td>
                          <td className="py-2.5 pr-3">
                            {p.receiptId ? (
                              <button
                                onClick={() => donationsApi.downloadReceiptPdf(p.receiptId!, p.receiptNumber)}
                                className="inline-flex items-center gap-1 font-semibold text-emerald-700 hover:underline"
                              >
                                <FileDown className="h-3.5 w-3.5" />
                                {p.receiptNumber || 'Télécharger'}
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
              page={paypalPage}
              size={paypalSize}
              totalElements={paypalTotal}
              totalPages={paypalTotalPages}
              onPageChange={setPaypalPage}
              onSizeChange={(next) => {
                setPaypalSize(next);
                setPaypalPage(0);
              }}
            />
          </div>

          <div className="card space-y-3">
            <h2 className="text-base font-bold text-slate-900">Suivi de mes dons matériels</h2>
            {myMaterial.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune proposition de don matériel soumise.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Lot</th>
                      <th className="py-2 pr-3">État</th>
                      <th className="py-2 pr-3">Quantité</th>
                      <th className="py-2 pr-3">Ville</th>
                      <th className="py-2 pr-3">Avancement</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {myMaterial.map((m) => (
                      <tr key={m.id}>
                        <td className="py-2.5 pr-3">
                          <div className="flex items-center gap-2.5">
                            {donationImages[m.id] && (
                              <a href={donationImages[m.id]!} target="_blank" rel="noreferrer">
                                <img
                                  src={donationImages[m.id]!}
                                  alt={m.description}
                                  className="h-10 w-12 shrink-0 rounded-lg border border-slate-200 object-cover"
                                />
                              </a>
                            )}
                            <span className="font-medium text-slate-800">{m.description}</span>
                          </div>
                        </td>
                        <td className="py-2.5 pr-3">{m.condition === 'NEW' ? 'Neuf' : 'Bon état'}</td>
                        <td className="py-2.5 pr-3">
                          {m.acceptedQuantity ? (
                            <span>
                              <strong>{m.acceptedQuantity}</strong> acceptées ({m.deliveredQuantity ?? 0} livrées)
                            </span>
                          ) : (
                            <span>{m.proposedQuantity} proposées</span>
                          )}
                        </td>
                        <td className="py-2.5 pr-3">{m.pickupCity}</td>
                        <td className="py-2.5 pr-3">
                          <StatusBadge value={m.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <PaginationBar
              page={matPage}
              size={matSize}
              totalElements={matTotal}
              totalPages={matTotalPages}
              onPageChange={setMatPage}
              onSizeChange={(next) => {
                setMatSize(next);
                setMatPage(0);
              }}
            />
          </div>
        </div>
      )}
    </div>
  );
};
