import React, { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { PayPalButtons, PayPalScriptProvider } from '@paypal/react-paypal-js';
import { CreditCard, FileDown, History, PackagePlus, UserCog } from 'lucide-react';
import { donationsApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { StatusBadge } from '../components/StatusBadge';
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

  const rawTab = searchParams.get('tab');
  const initialTab: 'paypal' | 'material' | 'history' =
    rawTab === 'material' || rawTab === 'history' ? rawTab : 'paypal';
  const initialNeedId = searchParams.get('needId') || '';

  const [tab, setTab] = useState<'paypal' | 'material' | 'history'>(initialTab);
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [openNeeds, setOpenNeeds] = useState<NeedResponse[]>([]);
  const [myMaterial, setMyMaterial] = useState<MaterialDonationResponse[]>([]);
  const [myPaypal, setMyPaypal] = useState<PayPalDonationResponse[]>([]);

  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  // PayPal form state (RF-16 / RF-17 / RF-18)
  const [paypalNeedId, setPaypalNeedId] = useState(initialNeedId);
  const [amount, setAmount] = useState<number>(25);
  const [currency, setCurrency] = useState<'EUR' | 'USD'>('EUR');
  const [paypalNotes, setPaypalNotes] = useState('');
  const [lastCompletedPaypal, setLastCompletedPaypal] = useState<PayPalDonationResponse | null>(null);

  // Material donation form state (RF-11 / RF-12)
  const [matNeedId, setMatNeedId] = useState(initialNeedId);
  const [matCategoryId, setMatCategoryId] = useState('');
  const [matCondition, setMatCondition] = useState<ItemCondition>('NEW');
  const [matQuantity, setMatQuantity] = useState(10);
  const [matCity, setMatCity] = useState('');
  const [matDesc, setMatDesc] = useState('');
  const [matNotes, setMatNotes] = useState('');
  const [submittingMat, setSubmittingMat] = useState(false);

  const loadData = useCallback(async () => {
    try {
      const [cats, needsPage, mats, pays] = await Promise.all([
        needsApi.listCategories(),
        needsApi.search({ size: 50 }),
        donationsApi.myMaterialDonations(),
        donationsApi.myPayPalDonations(),
      ]);
      setCategories(cats);
      if (cats.length > 0 && !matCategoryId) {
        setMatCategoryId(cats[0].id);
      }
      setOpenNeeds(
        needsPage.content.filter((n) => n.status === 'OPEN' || n.status === 'PARTIALLY_COVERED')
      );
      setMyMaterial(mats);
      setMyPaypal(pays);
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  }, [matCategoryId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const financialNeeds = openNeeds.filter((n) => n.acceptsFinancial);
  const equivalentMad = (Number(amount || 0) * RATES_TO_MAD[currency]).toFixed(2);

  const handleProposeMaterial = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmittingMat(true);
    setFeedback(null);
    try {
      await donationsApi.proposeMaterial({
        needId: matNeedId || null,
        categoryId: matCategoryId,
        description: matDesc,
        condition: matCondition,
        proposedQuantity: matQuantity,
        pickupCity: matCity,
        notes: matNotes || undefined,
      });
      setFeedback({
        type: 'ok',
        text: 'Votre proposition de don matériel a bien été enregistrée (statut : Proposé).',
      });
      setMatDesc('');
      setMatNotes('');
      await loadData();
      setTab('history');
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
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
            Contribuez par paiement en ligne PayPal ou don matériel en nature, et téléchargez vos reçus PDF.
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
            Mes Contributions ({myMaterial.length + myPaypal.length})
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

      {/* TAB 1 : PAYPAL CHECKOUT */}
      {tab === 'paypal' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="card space-y-4 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">
              1. Configurer votre don financier sécurisé (PayPal Orders v2)
            </h2>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Destination du don (RF-16)</label>
              <select
                value={paypalNeedId}
                onChange={(e) => setPaypalNeedId(e.target.value)}
                className="input-field"
              >
                <option value="">Fonds solidaire général (don libre)</option>
                {financialNeeds.map((n) => (
                  <option key={n.id} value={n.id}>
                    {n.title} — {n.city} (reste {n.remainingAmount} MAD)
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
                <label className="mb-1 block text-xs font-medium text-slate-700">Devise PayPal</label>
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
              <label className="mb-1 block text-xs font-medium text-slate-700">Message / Note (optionnel)</label>
              <input
                type="text"
                value={paypalNotes}
                onChange={(e) => setPaypalNotes(e.target.value)}
                className="input-field"
                placeholder="Encouragements pour les élèves..."
              />
            </div>
          </div>

          <div className="card flex flex-col justify-between space-y-4 lg:col-span-5">
            <div className="space-y-3">
              <h2 className="text-base font-bold text-slate-900">2. Finaliser avec PayPal Checkout</h2>
              <p className="text-xs text-slate-600">
                Aucune donnée de carte bancaire ne transite par MadrassaSolidarité. La commande est créée puis
                capturée exclusivement côté serveur (<code>donation-service</code>) avant génération de votre reçu PDF.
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
                      setFeedback(null);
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
                        setFeedback({ type: 'err', text: extractErrorMessage(err) });
                        throw err;
                      }
                    }}
                    onApprove={async (data) => {
                      try {
                        const completed = await donationsApi.capturePayPalOrder(data.orderID);
                        setLastCompletedPaypal(completed);
                        setFeedback({
                          type: 'ok',
                          text: `Paiement PayPal confirmé (${completed.amount} ${completed.currency}) ! Reçu n° ${completed.receiptNumber || ''}.`,
                        });
                        await loadData();
                      } catch (err) {
                        setFeedback({ type: 'err', text: extractErrorMessage(err) });
                      }
                    }}
                    onError={(err) => {
                      setFeedback({
                        type: 'err',
                        text: `Erreur PayPal Checkout : ${err instanceof Error ? err.message : 'Vérifiez PAYPAL_CLIENT_ID / PAYPAL_CLIENT_SECRET sur donation-service'}`,
                      });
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

            <p className="text-[11px] text-slate-400">
              Mode Sandbox : renseignez <code>VITE_PAYPAL_CLIENT_ID</code> côté front et{' '}
              <code>PAYPAL_CLIENT_ID</code> / <code>PAYPAL_CLIENT_SECRET</code> sur <code>donation-service</code>.
            </p>
          </div>
        </div>
      )}

      {/* TAB 2 : MATERIAL DONATION */}
      {tab === 'material' && (
        <form onSubmit={handleProposeMaterial} className="card max-w-2xl space-y-4">
          <h2 className="text-base font-bold text-slate-900">Proposer un don de matériel scolaire (RF-11 / RF-12)</h2>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Besoin ciblé (ou don libre)</label>
              <select value={matNeedId} onChange={(e) => setMatNeedId(e.target.value)} className="input-field">
                <option value="">Don libre (affecté par le responsable logistique)</option>
                {openNeeds.map((n) => (
                  <option key={n.id} value={n.id}>
                    {n.title} — {n.city} (manque {n.remainingQuantity} u.)
                  </option>
                ))}
              </select>
            </div>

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
          </div>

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

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Disponibilités / Notes</label>
            <input
              type="text"
              value={matNotes}
              onChange={(e) => setMatNotes(e.target.value)}
              className="input-field"
              placeholder="Disponible en semaine après 17h..."
            />
          </div>

          <button type="submit" disabled={submittingMat} className="btn-primary">
            {submittingMat ? 'Envoi en cours...' : 'Soumettre la proposition de don'}
          </button>
        </form>
      )}

      {/* TAB 3 : HISTORY & RECEIPTS */}
      {tab === 'history' && (
        <div className="space-y-6">
          <div className="card space-y-3">
            <h2 className="text-base font-bold text-slate-900">Mes dons financiers PayPal & Reçus PDF</h2>
            {myPaypal.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune transaction PayPal enregistrée.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Commande PayPal</th>
                      <th className="py-2 pr-3">Montant</th>
                      <th className="py-2 pr-3">Équivalent MAD</th>
                      <th className="py-2 pr-3">Statut</th>
                      <th className="py-2 pr-3">Reçu PDF</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {myPaypal.map((p) => (
                      <tr key={p.id}>
                        <td className="py-2.5 pr-3 font-mono">{p.orderId}</td>
                        <td className="py-2.5 pr-3 font-semibold">
                          {p.amount} {p.currency}
                        </td>
                        <td className="py-2.5 pr-3">{p.equivalentMad ?? '—'} MAD</td>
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
                              {p.receiptNumber || 'PDF'}
                            </button>
                          ) : (
                            <span className="text-slate-400">—</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card space-y-3">
            <h2 className="text-base font-bold text-slate-900">Suivi logistique de mes dons matériels (RF-15)</h2>
            {myMaterial.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune proposition de don matériel soumise.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Description</th>
                      <th className="py-2 pr-3">État</th>
                      <th className="py-2 pr-3">Qté proposée / acceptée</th>
                      <th className="py-2 pr-3">Ville</th>
                      <th className="py-2 pr-3">Statut logistique</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {myMaterial.map((m) => (
                      <tr key={m.id}>
                        <td className="py-2.5 pr-3 font-medium text-slate-800">{m.description}</td>
                        <td className="py-2.5 pr-3">{m.condition === 'NEW' ? 'Neuf' : 'Bon état'}</td>
                        <td className="py-2.5 pr-3">
                          {m.proposedQuantity} / <strong>{m.acceptedQuantity ?? '—'}</strong>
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
          </div>
        </div>
      )}
    </div>
  );
};
