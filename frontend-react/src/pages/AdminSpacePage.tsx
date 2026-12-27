import React, { useCallback, useEffect, useState } from 'react';
import {
  BarChart3,
  Building2,
  Check,
  Edit3,
  ExternalLink,
  FileSpreadsheet,
  FileText,
  KeyRound,
  Layers,
  Plus,
  Search,
  ShieldAlert,
  Trash2,
  Users,
  X,
} from 'lucide-react';
import { adminApi, analyticsApi, donationsApi, mediaApi, needsApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';
import { AnalyticsCharts } from '../components/AnalyticsCharts';
import {
  MOROCCAN_REGIONS,
  type AuditLogResponse,
  type CategoryResponse,
  type DashboardResponse,
  type MediaFileResponse,
  type PayPalDonationResponse,
  type Role,
  type StructureResponse,
  type StructureType,
  type UserResponse,
  type ValidationStatus,
} from '../types';

export const AdminSpacePage: React.FC = () => {
  const { user: currentUser } = useAuth();
  const [tab, setTab] = useState<'dashboard' | 'structures' | 'categories' | 'users' | 'audit'>('dashboard');
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  const [dashboard, setDashboard] = useState<DashboardResponse | null>(null);
  const [structures, setStructures] = useState<StructureResponse[]>([]);
  const [structureMedia, setStructureMedia] = useState<Record<string, MediaFileResponse[]>>({});
  const [structFilter, setStructFilter] = useState<ValidationStatus | ''>('PENDING');
  const [rejectReasons, setRejectReasons] = useState<Record<string, string>>({});

  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [newCatName, setNewCatName] = useState('');
  const [newCatDesc, setNewCatDesc] = useState('');
  const [paypalTx, setPaypalTx] = useState<PayPalDonationResponse[]>([]);

  // Users CRUD state
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [userSearch, setUserSearch] = useState('');
  const [userRoleFilter, setUserRoleFilter] = useState<Role | ''>('');

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [createForm, setCreateForm] = useState<{
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    phone: string;
    role: Role;
    structureName: string;
    structureType: StructureType;
    region: string;
    city: string;
    address: string;
  }>({
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    phone: '',
    role: 'DONOR',
    structureName: '',
    structureType: 'SCHOOL',
    region: MOROCCAN_REGIONS[8],
    city: '',
    address: '',
  });

  const [editingUser, setEditingUser] = useState<UserResponse | null>(null);
  const [editForm, setEditForm] = useState<{
    firstName: string;
    lastName: string;
    email: string;
    phone: string;
    role: Role;
  }>({ firstName: '', lastName: '', email: '', phone: '', role: 'DONOR' });

  const [resetPwdUser, setResetPwdUser] = useState<UserResponse | null>(null);
  const [resetPwdValue, setResetPwdValue] = useState('');

  const [auditLogs, setAuditLogs] = useState<AuditLogResponse[]>([]);
  const [auditFilter, setAuditFilter] = useState('');

  const loadAll = useCallback(async () => {
    try {
      const [dash, structs, cats, txs, usrs, audits] = await Promise.all([
        analyticsApi.dashboard().catch(() => null),
        adminApi.listStructures({ status: structFilter, size: 50 }),
        needsApi.listAllCategoriesAdmin(),
        donationsApi.listPayPalDonations(0, 30),
        adminApi.listUsers({ q: userSearch.trim() || undefined, role: userRoleFilter, page: 0, size: 50 }),
        analyticsApi.auditLogs({ entityType: auditFilter || undefined, size: 40 }).catch(() => ({
          content: [],
          totalElements: 0,
          totalPages: 0,
          number: 0,
          size: 40,
        })),
      ]);
      setDashboard(dash);
      setStructures(structs.content);
      setCategories(cats);
      setPaypalTx(txs.content);
      setUsers(usrs.content);
      setAuditLogs(audits.content);

      // Charger les images et justificatifs PDF des structures listees
      const mediaEntries = await Promise.all(
        structs.content.map(async (s) => {
          try {
            const files = await mediaApi.listForStructure(s.id);
            return [s.id, files] as const;
          } catch {
            return [s.id, [] as MediaFileResponse[]] as const;
          }
        })
      );
      setStructureMedia(Object.fromEntries(mediaEntries));
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  }, [structFilter, auditFilter, userSearch, userRoleFilter]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleValidateStructure = async (id: string, status: 'APPROVED' | 'REJECTED') => {
    setFeedback(null);
    const reason = rejectReasons[id]?.trim();
    if (status === 'REJECTED' && !reason) {
      setFeedback({ type: 'err', text: 'Veuillez saisir un motif de rejet obligatoire (RF-04).' });
      return;
    }
    try {
      await adminApi.updateStructureStatus(id, status, reason);
      setFeedback({
        type: 'ok',
        text: `Structure ${status === 'APPROVED' ? 'approuvée' : 'rejetée'} (événement Kafka structure.validated publié).`,
      });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      await needsApi.createCategory({ name: newCatName, description: newCatDesc || undefined });
      setNewCatName('');
      setNewCatDesc('');
      setFeedback({ type: 'ok', text: 'Catégorie créée.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleToggleCategory = async (id: string) => {
    try {
      await needsApi.toggleCategory(id);
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      await adminApi.createUser({
        firstName: createForm.firstName,
        lastName: createForm.lastName,
        email: createForm.email,
        password: createForm.password,
        phone: createForm.phone || undefined,
        role: createForm.role,
        structure:
          createForm.role === 'BENEFICIARY'
            ? {
                name: createForm.structureName,
                type: createForm.structureType,
                region: createForm.region,
                city: createForm.city,
                address: createForm.address || undefined,
              }
            : undefined,
      });
      setShowCreateModal(false);
      setCreateForm({
        firstName: '',
        lastName: '',
        email: '',
        password: '',
        phone: '',
        role: 'DONOR',
        structureName: '',
        structureType: 'SCHOOL',
        region: MOROCCAN_REGIONS[8],
        city: '',
        address: '',
      });
      setFeedback({ type: 'ok', text: 'Compte utilisateur créé avec succès.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const openEditUser = (u: UserResponse) => {
    setEditingUser(u);
    setEditForm({
      firstName: u.firstName,
      lastName: u.lastName,
      email: u.email,
      phone: u.phone || '',
      role: u.role,
    });
  };

  const handleUpdateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingUser) return;
    setFeedback(null);
    try {
      await adminApi.updateUser(editingUser.id, {
        firstName: editForm.firstName,
        lastName: editForm.lastName,
        email: editForm.email,
        phone: editForm.phone || undefined,
        role: editForm.role,
      });
      setEditingUser(null);
      setFeedback({ type: 'ok', text: 'Compte utilisateur modifié avec succès.' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleToggleUser = async (userId: string, enabled: boolean) => {
    setFeedback(null);
    try {
      await adminApi.updateUserEnabled(userId, enabled);
      setFeedback({
        type: 'ok',
        text: enabled ? 'Compte réactivé.' : 'Compte désactivé et sessions révoquées.',
      });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!resetPwdUser) return;
    setFeedback(null);
    try {
      await adminApi.resetUserPassword(resetPwdUser.id, resetPwdValue);
      setResetPwdUser(null);
      setResetPwdValue('');
      setFeedback({ type: 'ok', text: 'Nouveau mot de passe défini et sessions actives révoquées.' });
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  const handleDeleteUser = async (u: UserResponse) => {
    if (!window.confirm(`Supprimer définitivement le compte de ${u.firstName} ${u.lastName} (${u.email}) ?`)) {
      return;
    }
    setFeedback(null);
    try {
      await adminApi.deleteUser(u.id);
      setFeedback({ type: 'ok', text: 'Compte utilisateur supprimé (suppression logique & sessions révoquées).' });
      await loadAll();
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Console d’Administration</h1>
          <p className="text-xs text-slate-500">
            Validation des structures & justificatifs PDF, gestion complète des comptes (RBAC), PayPal et audit Kafka.
          </p>
        </div>

        <div className="flex flex-wrap gap-1.5 rounded-xl bg-slate-200/70 p-1 text-xs font-medium">
          <button
            onClick={() => setTab('dashboard')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'dashboard' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <BarChart3 className="h-3.5 w-3.5" />
            Dashboard Global
          </button>
          <button
            onClick={() => setTab('structures')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'structures' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Building2 className="h-3.5 w-3.5" />
            Structures & PDF
          </button>
          <button
            onClick={() => setTab('categories')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'categories' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Layers className="h-3.5 w-3.5" />
            Catégories & PayPal
          </button>
          <button
            onClick={() => setTab('users')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'users' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Users className="h-3.5 w-3.5" />
            Utilisateurs
          </button>
          <button
            onClick={() => setTab('audit')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'audit' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <ShieldAlert className="h-3.5 w-3.5" />
            Journal d’Audit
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

      {/* TAB 1 : GLOBAL DASHBOARD */}
      {tab === 'dashboard' &&
        (dashboard ? (
          <AnalyticsCharts data={dashboard} />
        ) : (
          <div className="card text-xs text-slate-500">Chargement du tableau de bord global...</div>
        ))}

      {/* TAB 2 : VALIDATE BENEFICIARY STRUCTURES WITH GRIDFS IMAGES & PDFs */}
      {tab === 'structures' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">
              Validation des structures bénéficiaires & contrôle des justificatifs PDF
            </h2>
            <select
              value={structFilter}
              onChange={(e) => setStructFilter(e.target.value as ValidationStatus | '')}
              className="input-field !w-48 !py-1.5 !text-xs"
            >
              <option value="PENDING">En attente (PENDING)</option>
              <option value="APPROVED">Validées (APPROVED)</option>
              <option value="REJECTED">Rejetées (REJECTED)</option>
              <option value="">Toutes</option>
            </select>
          </div>

          {structures.length === 0 ? (
            <p className="text-xs text-slate-500">Aucune structure trouvée pour ce filtre.</p>
          ) : (
            <div className="space-y-4">
              {structures.map((s) => {
                const media = structureMedia[s.id] || [];
                const imgs = media.filter((m) => m.type === 'IMAGE');
                const docs = media.filter((m) => m.type === 'DOCUMENT');
                return (
                  <div key={s.id} className="space-y-3 rounded-xl border border-slate-200 p-4">
                    <div className="flex flex-col justify-between gap-3 lg:flex-row lg:items-start">
                      <div className="space-y-1.5 text-xs">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-bold text-slate-900">{s.name}</span>
                          <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                            {s.type === 'SCHOOL' ? 'École' : 'Association'}
                          </span>
                          <StatusBadge value={s.validationStatus} />
                          <span
                            className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${
                              docs.length > 0
                                ? 'bg-emerald-50 text-emerald-700'
                                : 'bg-amber-100 text-amber-800'
                            }`}
                          >
                            {docs.length} PDF • {imgs.length} photo{imgs.length > 1 ? 's' : ''}
                          </span>
                        </div>
                        <p className="text-slate-600">
                          {s.city} • {s.region} {s.address ? `(${s.address})` : ''}
                        </p>
                        {s.description && <p className="text-slate-500">{s.description}</p>}
                        {s.rejectionReason && (
                          <p className="font-medium text-rose-700">Motif du rejet : {s.rejectionReason}</p>
                        )}
                      </div>

                      {s.validationStatus === 'PENDING' && (
                        <div className="flex flex-wrap items-center gap-2">
                          <button
                            onClick={() => handleValidateStructure(s.id, 'APPROVED')}
                            disabled={docs.length === 0}
                            title={
                              docs.length === 0
                                ? 'Au moins 1 justificatif PDF est requis pour approuver'
                                : 'Approuver la structure'
                            }
                            className="btn-primary !px-3 !py-1.5 !text-xs disabled:opacity-50"
                          >
                            <Check className="h-3.5 w-3.5" />
                            Approuver
                          </button>
                          <input
                            type="text"
                            value={rejectReasons[s.id] || ''}
                            onChange={(e) =>
                              setRejectReasons((prev) => ({ ...prev, [s.id]: e.target.value }))
                            }
                            placeholder="Motif en cas de rejet..."
                            className="input-field !w-48 !py-1.5 !text-xs"
                          />
                          <button
                            onClick={() => handleValidateStructure(s.id, 'REJECTED')}
                            className="btn-secondary !px-3 !py-1.5 !text-xs !text-rose-600"
                          >
                            <X className="h-3.5 w-3.5" />
                            Rejeter
                          </button>
                        </div>
                      )}
                    </div>

                    {/* Pièces PDF & miniatures photos */}
                    {(docs.length > 0 || imgs.length > 0) && (
                      <div className="flex flex-wrap items-center gap-3 border-t border-slate-100 pt-3">
                        {docs.map((doc) => (
                          <button
                            key={doc.id}
                            type="button"
                            onClick={() => mediaApi.openPrivateDocument(doc.id, doc.originalName)}
                            className="inline-flex items-center gap-1.5 rounded-lg border border-rose-200 bg-rose-50/60 px-2.5 py-1.5 text-xs font-medium text-rose-900 hover:bg-rose-100"
                          >
                            <FileText className="h-3.5 w-3.5 text-rose-600" />
                            <span>{doc.originalName}</span>
                            <ExternalLink className="h-3 w-3 opacity-70" />
                          </button>
                        ))}
                        {imgs.map((img) => (
                          <a
                            key={img.id}
                            href={mediaApi.publicFileUrl(img.id)}
                            target="_blank"
                            rel="noreferrer"
                            className="overflow-hidden rounded-lg border border-slate-200"
                            title={img.originalName}
                          >
                            <img
                              src={mediaApi.publicFileUrl(img.id)}
                              alt={img.originalName}
                              className="h-12 w-16 object-cover"
                            />
                          </a>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* TAB 3 : CATEGORIES & PAYPAL SUPERVISION */}
      {tab === 'categories' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="card space-y-4 lg:col-span-5">
            <h2 className="text-base font-bold text-slate-900">Nomenclature des catégories (CU-27)</h2>
            <form onSubmit={handleCreateCategory} className="space-y-3">
              <input
                type="text"
                required
                value={newCatName}
                onChange={(e) => setNewCatName(e.target.value)}
                placeholder="Nouvelle catégorie..."
                className="input-field"
              />
              <input
                type="text"
                value={newCatDesc}
                onChange={(e) => setNewCatDesc(e.target.value)}
                placeholder="Description courte..."
                className="input-field"
              />
              <button type="submit" className="btn-primary w-full !py-1.5 !text-xs">
                Ajouter la catégorie
              </button>
            </form>

            <div className="divide-y divide-slate-100 text-xs">
              {categories.map((c) => (
                <div key={c.id} className="flex items-center justify-between py-2.5">
                  <div>
                    <p className="font-semibold text-slate-800">{c.name}</p>
                    <p className="text-[11px] text-slate-500">{c.description}</p>
                  </div>
                  <button
                    onClick={() => handleToggleCategory(c.id)}
                    className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold ${
                      c.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-500'
                    }`}
                  >
                    {c.active ? 'Active' : 'Désactivée'}
                  </button>
                </div>
              ))}
            </div>
          </div>

          <div className="card space-y-3 lg:col-span-7">
            <h2 className="text-base font-bold text-slate-900">Supervision des transactions PayPal (CU-28)</h2>
            {paypalTx.length === 0 ? (
              <p className="text-xs text-slate-500">Aucune transaction PayPal enregistrée.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Order ID</th>
                      <th className="py-2 pr-3">Capture ID</th>
                      <th className="py-2 pr-3">Montant</th>
                      <th className="py-2 pr-3">Équiv. MAD</th>
                      <th className="py-2 pr-3">Statut</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {paypalTx.map((tx) => (
                      <tr key={tx.id}>
                        <td className="py-2.5 pr-3 font-mono">{tx.orderId}</td>
                        <td className="py-2.5 pr-3 font-mono">{tx.captureId || '—'}</td>
                        <td className="py-2.5 pr-3 font-semibold">
                          {tx.amount} {tx.currency}
                        </td>
                        <td className="py-2.5 pr-3">{tx.equivalentMad ?? '—'} MAD</td>
                        <td className="py-2.5 pr-3">
                          <StatusBadge value={tx.status} />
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

      {/* TAB 4 : FULL ADMIN USER CRUD (CREATE, EDIT, RESET PASSWORD, ENABLE/DISABLE, DELETE) */}
      {tab === 'users' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-bold text-slate-900">Gestion complète des comptes utilisateurs</h2>
              <p className="text-xs text-slate-500">
                Création, modification, réinitialisation du mot de passe, activation/désactivation et suppression.
              </p>
            </div>
            <button onClick={() => setShowCreateModal(true)} className="btn-primary !py-1.5 !text-xs">
              <Plus className="h-3.5 w-3.5" />
              Créer un utilisateur
            </button>
          </div>

          {/* Barre de recherche & filtre par role */}
          <div className="flex flex-wrap gap-3">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={userSearch}
                onChange={(e) => setUserSearch(e.target.value)}
                placeholder="Rechercher par nom, prénom ou e-mail..."
                className="input-field !pl-9 !text-xs"
              />
            </div>
            <select
              value={userRoleFilter}
              onChange={(e) => setUserRoleFilter(e.target.value as Role | '')}
              className="input-field !w-48 !text-xs"
            >
              <option value="">Tous les rôles</option>
              <option value="DONOR">DONOR (Donateur)</option>
              <option value="BENEFICIARY">BENEFICIARY (Structure)</option>
              <option value="LOGISTICS">LOGISTICS (Logistique)</option>
              <option value="ADMIN">ADMIN (Administrateur)</option>
            </select>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-slate-200 text-slate-500">
                <tr>
                  <th className="py-2 pr-3">Utilisateur</th>
                  <th className="py-2 pr-3">Email & Téléphone</th>
                  <th className="py-2 pr-3">Rôle / Structure</th>
                  <th className="py-2 pr-3">État</th>
                  <th className="py-2 pr-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {users.map((u) => {
                  const isSelf = currentUser?.id === u.id;
                  return (
                    <tr key={u.id}>
                      <td className="py-2.5 pr-3 font-semibold text-slate-800">
                        {u.firstName} {u.lastName}
                        {isSelf && (
                          <span className="ml-1.5 rounded bg-emerald-100 px-1.5 py-0.5 text-[10px] text-emerald-800">
                            Vous
                          </span>
                        )}
                      </td>
                      <td className="py-2.5 pr-3">
                        <div>{u.email}</div>
                        {u.phone && <div className="text-[11px] text-slate-400">{u.phone}</div>}
                      </td>
                      <td className="py-2.5 pr-3">
                        <span className="rounded bg-slate-100 px-2 py-0.5 font-semibold text-slate-700">
                          {u.role}
                        </span>
                        {u.structure && (
                          <div className="mt-1 text-[11px] text-slate-500">
                            {u.structure.name} (<StatusBadge value={u.structure.validationStatus} />)
                          </div>
                        )}
                      </td>
                      <td className="py-2.5 pr-3">
                        <button
                          disabled={isSelf}
                          onClick={() => handleToggleUser(u.id, !u.enabled)}
                          className={`rounded-lg px-2.5 py-1 text-[11px] font-semibold disabled:opacity-50 ${
                            u.enabled ? 'bg-emerald-50 text-emerald-700' : 'bg-rose-50 text-rose-700'
                          }`}
                        >
                          {u.enabled ? 'Actif' : 'Désactivé'}
                        </button>
                      </td>
                      <td className="py-2.5 pr-3 text-right">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            onClick={() => openEditUser(u)}
                            className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
                            title="Modifier le compte"
                          >
                            <Edit3 className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setResetPwdUser(u);
                              setResetPwdValue('');
                            }}
                            className="rounded-lg p-1.5 text-amber-700 hover:bg-amber-50"
                            title="Réinitialiser le mot de passe"
                          >
                            <KeyRound className="h-3.5 w-3.5" />
                          </button>
                          <button
                            type="button"
                            disabled={isSelf}
                            onClick={() => handleDeleteUser(u)}
                            className="rounded-lg p-1.5 text-rose-600 hover:bg-rose-50 disabled:opacity-30"
                            title={isSelf ? 'Impossible de supprimer votre propre compte' : 'Supprimer le compte'}
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* MODAL : CREER UN UTILISATEUR */}
      {showCreateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={handleCreateUser} className="card max-h-[90vh] w-full max-w-lg space-y-4 overflow-y-auto">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-slate-900">Créer un nouveau compte utilisateur</h3>
              <button type="button" onClick={() => setShowCreateModal(false)} className="text-slate-400 hover:text-slate-700">
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Prénom *</label>
                <input
                  type="text"
                  required
                  value={createForm.firstName}
                  onChange={(e) => setCreateForm({ ...createForm, firstName: e.target.value })}
                  className="input-field"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Nom *</label>
                <input
                  type="text"
                  required
                  value={createForm.lastName}
                  onChange={(e) => setCreateForm({ ...createForm, lastName: e.target.value })}
                  className="input-field"
                />
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Email *</label>
                <input
                  type="email"
                  required
                  value={createForm.email}
                  onChange={(e) => setCreateForm({ ...createForm, email: e.target.value })}
                  className="input-field"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Téléphone</label>
                <input
                  type="tel"
                  value={createForm.phone}
                  onChange={(e) => setCreateForm({ ...createForm, phone: e.target.value })}
                  className="input-field"
                />
              </div>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Rôle *</label>
                <select
                  value={createForm.role}
                  onChange={(e) => setCreateForm({ ...createForm, role: e.target.value as Role })}
                  className="input-field"
                >
                  <option value="DONOR">DONOR</option>
                  <option value="BENEFICIARY">BENEFICIARY</option>
                  <option value="LOGISTICS">LOGISTICS</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Mot de passe initial *</label>
                <input
                  type="password"
                  required
                  minLength={8}
                  value={createForm.password}
                  onChange={(e) => setCreateForm({ ...createForm, password: e.target.value })}
                  className="input-field"
                  placeholder="Min 8 car., Maj, min, chiffre"
                />
              </div>
            </div>

            {createForm.role === 'BENEFICIARY' && (
              <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-3">
                <p className="text-xs font-semibold text-slate-800">Structure rattachée</p>
                <div className="grid gap-3 sm:grid-cols-2">
                  <input
                    type="text"
                    required
                    placeholder="Nom de la structure *"
                    value={createForm.structureName}
                    onChange={(e) => setCreateForm({ ...createForm, structureName: e.target.value })}
                    className="input-field"
                  />
                  <select
                    value={createForm.structureType}
                    onChange={(e) => setCreateForm({ ...createForm, structureType: e.target.value as StructureType })}
                    className="input-field"
                  >
                    <option value="SCHOOL">École</option>
                    <option value="ASSOCIATION">Association</option>
                  </select>
                </div>
                <div className="grid gap-3 sm:grid-cols-2">
                  <select
                    value={createForm.region}
                    onChange={(e) => setCreateForm({ ...createForm, region: e.target.value })}
                    className="input-field"
                  >
                    {MOROCCAN_REGIONS.map((r) => (
                      <option key={r} value={r}>
                        {r}
                      </option>
                    ))}
                  </select>
                  <input
                    type="text"
                    required
                    placeholder="Ville *"
                    value={createForm.city}
                    onChange={(e) => setCreateForm({ ...createForm, city: e.target.value })}
                    className="input-field"
                  />
                </div>
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setShowCreateModal(false)} className="btn-secondary !text-xs">
                Annuler
              </button>
              <button type="submit" className="btn-primary !text-xs">
                Créer le compte
              </button>
            </div>
          </form>
        </div>
      )}

      {/* MODAL : MODIFIER UN UTILISATEUR */}
      {editingUser && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={handleUpdateUser} className="card w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-slate-900">
                Modifier {editingUser.firstName} {editingUser.lastName}
              </h3>
              <button type="button" onClick={() => setEditingUser(null)} className="text-slate-400 hover:text-slate-700">
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Prénom *</label>
                <input
                  type="text"
                  required
                  value={editForm.firstName}
                  onChange={(e) => setEditForm({ ...editForm, firstName: e.target.value })}
                  className="input-field"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Nom *</label>
                <input
                  type="text"
                  required
                  value={editForm.lastName}
                  onChange={(e) => setEditForm({ ...editForm, lastName: e.target.value })}
                  className="input-field"
                />
              </div>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Email *</label>
              <input
                type="email"
                required
                value={editForm.email}
                onChange={(e) => setEditForm({ ...editForm, email: e.target.value })}
                className="input-field"
              />
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Téléphone</label>
                <input
                  type="tel"
                  value={editForm.phone}
                  onChange={(e) => setEditForm({ ...editForm, phone: e.target.value })}
                  className="input-field"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">Rôle RBAC *</label>
                <select
                  value={editForm.role}
                  disabled={editingUser.role === 'BENEFICIARY'}
                  onChange={(e) => setEditForm({ ...editForm, role: e.target.value as Role })}
                  className="input-field disabled:opacity-60"
                >
                  <option value="DONOR">DONOR</option>
                  {editingUser.role === 'BENEFICIARY' && <option value="BENEFICIARY">BENEFICIARY</option>}
                  <option value="LOGISTICS">LOGISTICS</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setEditingUser(null)} className="btn-secondary !text-xs">
                Annuler
              </button>
              <button type="submit" className="btn-primary !text-xs">
                Enregistrer
              </button>
            </div>
          </form>
        </div>
      )}

      {/* MODAL : REINITIALISER LE MOT DE PASSE */}
      {resetPwdUser && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <form onSubmit={handleResetPassword} className="card w-full max-w-sm space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-slate-900">Réinitialiser le mot de passe</h3>
              <button type="button" onClick={() => setResetPwdUser(null)} className="text-slate-400 hover:text-slate-700">
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="text-xs text-slate-600">
              Définir un nouveau mot de passe pour <strong>{resetPwdUser.email}</strong> (min. 8 caractères, 1
              majuscule, 1 minuscule, 1 chiffre).
            </p>
            <input
              type="password"
              required
              minLength={8}
              value={resetPwdValue}
              onChange={(e) => setResetPwdValue(e.target.value)}
              placeholder="Nouveau mot de passe..."
              className="input-field"
            />
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => setResetPwdUser(null)} className="btn-secondary !text-xs">
                Annuler
              </button>
              <button type="submit" className="btn-primary !text-xs">
                Valider
              </button>
            </div>
          </form>
        </div>
      )}

      {/* TAB 5 : IMMUTABLE AUDIT LOGS */}
      {tab === 'audit' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">
              Journal d’audit chronologique immuable (alimenté par Apache Kafka)
            </h2>
            <div className="flex items-center gap-2">
              <select
                value={auditFilter}
                onChange={(e) => setAuditFilter(e.target.value)}
                className="input-field !w-56 !py-1.5 !text-xs"
              >
                <option value="">Toutes les entités</option>
                <option value="BENEFICIARY_STRUCTURE">Structures bénéficiaires</option>
                <option value="PAYPAL_DONATION">Transactions PayPal</option>
                <option value="MATERIAL_DONATION">Dons matériels</option>
                <option value="DISTRIBUTION">Distributions & Réceptions</option>
              </select>
              <button onClick={() => analyticsApi.exportAuditCsv()} className="btn-secondary !py-1.5 !text-xs">
                <FileSpreadsheet className="h-3.5 w-3.5" />
                CSV
              </button>
            </div>
          </div>

          {auditLogs.length === 0 ? (
            <p className="text-xs text-slate-500">Aucune entrée d’audit enregistrée.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-500">
                  <tr>
                    <th className="py-2 pr-3">Horodatage</th>
                    <th className="py-2 pr-3">Entité</th>
                    <th className="py-2 pr-3">Transition</th>
                    <th className="py-2 pr-3">Détail</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {auditLogs.map((log) => (
                    <tr key={log.id}>
                      <td className="whitespace-nowrap py-2.5 pr-3 text-slate-500">
                        {new Date(log.changedAt).toLocaleString('fr-FR')}
                      </td>
                      <td className="py-2.5 pr-3 font-medium text-slate-800">
                        {log.entityType}
                        <span className="ml-1 font-mono text-[11px] text-slate-400">
                          #{log.entityId.slice(0, 8)}
                        </span>
                      </td>
                      <td className="py-2.5 pr-3">
                        {log.oldStatus ? (
                          <StatusBadge value={log.oldStatus} />
                        ) : (
                          <span className="text-slate-400">—</span>
                        )}
                        <span className="mx-1.5 text-slate-400">→</span>
                        <StatusBadge value={log.newStatus} />
                      </td>
                      <td className="py-2.5 pr-3 text-slate-600">{log.comment || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
