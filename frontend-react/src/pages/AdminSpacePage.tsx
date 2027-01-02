import React, { useCallback, useEffect, useState } from 'react';
import {
  BarChart3,
  Building2,
  Check,
  Edit3,
  ExternalLink,
  FileDown,
  FileSpreadsheet,
  FileText,
  KeyRound,
  Layers,
  Loader2,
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
import { useToast } from '../context/ToastContext';
import { StatusBadge } from '../components/StatusBadge';
import { AnalyticsCharts } from '../components/AnalyticsCharts';
import { PaginationBar } from '../components/PaginationBar';
import {
  MOROCCAN_REGIONS,
  type AuditLogResponse,
  type CategoryResponse,
  type DashboardResponse,
  type MediaFileResponse,
  type PayPalDonationResponse,
  type PayPalDonationStatus,
  type Role,
  type StructureResponse,
  type StructureType,
  type UserResponse,
  type ValidationStatus,
} from '../types';

const ENTITY_LABELS: Record<string, string> = {
  BENEFICIARY_STRUCTURE: 'Structure bénéficiaire',
  PAYPAL_DONATION: 'Don PayPal',
  MATERIAL_DONATION: 'Don matériel',
  DISTRIBUTION: 'Distribution & Réception',
};

export const AdminSpacePage: React.FC = () => {
  const { user: currentUser } = useAuth();
  const toast = useToast();
  const [tab, setTab] = useState<'dashboard' | 'structures' | 'categories' | 'users' | 'audit'>('dashboard');
  const [busyId, setBusyId] = useState<string | null>(null);

  const [dashboard, setDashboard] = useState<DashboardResponse | null>(null);
  const [structures, setStructures] = useState<StructureResponse[]>([]);
  const [structPage, setStructPage] = useState(0);
  const [structSize, setStructSize] = useState(5);
  const [structTotal, setStructTotal] = useState(0);
  const [structTotalPages, setStructTotalPages] = useState(0);
  const [pendingStructuresCount, setPendingStructuresCount] = useState(0);
  const [structureMedia, setStructureMedia] = useState<Record<string, MediaFileResponse[]>>({});
  const [structFilter, setStructFilter] = useState<ValidationStatus | ''>('PENDING');
  const [rejectReasons, setRejectReasons] = useState<Record<string, string>>({});

  // Categories CRUD (pagination serveur 5 / 10)
  const [categories, setCategories] = useState<CategoryResponse[]>([]);
  const [catPage, setCatPage] = useState(0);
  const [catSize, setCatSize] = useState(5);
  const [catTotal, setCatTotal] = useState(0);
  const [catTotalPages, setCatTotalPages] = useState(0);
  const [newCatName, setNewCatName] = useState('');
  const [newCatDesc, setNewCatDesc] = useState('');
  const [editingCatId, setEditingCatId] = useState<string | null>(null);
  const [editCatName, setEditCatName] = useState('');
  const [editCatDesc, setEditCatDesc] = useState('');

  // PayPal Supervision + filtres serveur + pagination serveur
  const [paypalTx, setPaypalTx] = useState<PayPalDonationResponse[]>([]);
  const [paypalPage, setPaypalPage] = useState(0);
  const [paypalSize, setPaypalSize] = useState(5);
  const [paypalTotal, setPaypalTotal] = useState(0);
  const [paypalTotalPages, setPaypalTotalPages] = useState(0);
  const [paypalSearch, setPaypalSearch] = useState('');
  const [paypalStatusFilter, setPaypalStatusFilter] = useState<PayPalDonationStatus | ''>('');

  // Users CRUD state (pagination serveur 5 / 10)
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [userPage, setUserPage] = useState(0);
  const [userSize, setUserSize] = useState(10);
  const [userTotal, setUserTotal] = useState(0);
  const [userTotalPages, setUserTotalPages] = useState(0);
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
  const [auditPage, setAuditPage] = useState(0);
  const [auditSize, setAuditSize] = useState(10);
  const [auditTotal, setAuditTotal] = useState(0);
  const [auditTotalPages, setAuditTotalPages] = useState(0);
  const [auditFilter, setAuditFilter] = useState('');

  const loadDashboard = useCallback(async () => {
    const dash = await analyticsApi.dashboard().catch(() => null);
    setDashboard(dash);
  }, []);

  const loadStructures = useCallback(async () => {
    try {
      const [structs, pendingRes] = await Promise.all([
        adminApi.listStructures({ status: structFilter, page: structPage, size: structSize }),
        adminApi.listStructures({ status: 'PENDING', page: 0, size: 1 }),
      ]);
      setStructures(structs.content);
      setStructTotal(structs.totalElements);
      setStructTotalPages(structs.totalPages);
      setPendingStructuresCount(pendingRes.totalElements);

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
      toast.error(extractErrorMessage(err));
    }
  }, [structFilter, structPage, structSize, toast]);

  const loadCategories = useCallback(async () => {
    try {
      const res = await needsApi.listCategoriesPaged(catPage, catSize);
      setCategories(res.content);
      setCatTotal(res.totalElements);
      setCatTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [catPage, catSize, toast]);

  const loadPaypal = useCallback(async () => {
    try {
      const res = await donationsApi.listPayPalDonations({
        q: paypalSearch.trim() || undefined,
        status: paypalStatusFilter,
        page: paypalPage,
        size: paypalSize,
      });
      setPaypalTx(res.content);
      setPaypalTotal(res.totalElements);
      setPaypalTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [paypalSearch, paypalStatusFilter, paypalPage, paypalSize, toast]);

  const loadUsers = useCallback(async () => {
    try {
      const res = await adminApi.listUsers({
        q: userSearch.trim() || undefined,
        role: userRoleFilter,
        page: userPage,
        size: userSize,
      });
      setUsers(res.content);
      setUserTotal(res.totalElements);
      setUserTotalPages(res.totalPages);
    } catch (err) {
      toast.error(extractErrorMessage(err));
    }
  }, [userSearch, userRoleFilter, userPage, userSize, toast]);

  const loadAudit = useCallback(async () => {
    try {
      const res = await analyticsApi.auditLogs({
        entityType: auditFilter || undefined,
        page: auditPage,
        size: auditSize,
      });
      setAuditLogs(res.content);
      setAuditTotal(res.totalElements);
      setAuditTotalPages(res.totalPages);
    } catch {
      setAuditLogs([]);
      setAuditTotal(0);
      setAuditTotalPages(0);
    }
  }, [auditFilter, auditPage, auditSize]);

  const loadAll = useCallback(async () => {
    await Promise.all([loadDashboard(), loadStructures(), loadCategories(), loadPaypal(), loadUsers(), loadAudit()]);
  }, [loadDashboard, loadStructures, loadCategories, loadPaypal, loadUsers, loadAudit]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  useEffect(() => {
    loadStructures();
  }, [loadStructures]);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    loadPaypal();
  }, [loadPaypal]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  useEffect(() => {
    loadAudit();
  }, [loadAudit]);

  const handleValidateStructure = async (id: string, status: 'APPROVED' | 'REJECTED') => {
    const reason = rejectReasons[id]?.trim();
    if (status === 'REJECTED' && !reason) {
      toast.error('Veuillez indiquer un motif avant de rejeter cette structure.');
      return;
    }
    setBusyId(id);
    try {
      await adminApi.updateStructureStatus(id, status, reason);
      toast.success(status === 'APPROVED' ? 'Structure approuvée avec succès.' : 'Structure refusée.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  // ---------- Categories CRUD ----------

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusyId('cat-create');
    try {
      await needsApi.createCategory({ name: newCatName, description: newCatDesc || undefined });
      setNewCatName('');
      setNewCatDesc('');
      toast.success('Catégorie ajoutée.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const startEditCategory = (c: CategoryResponse) => {
    setEditingCatId(c.id);
    setEditCatName(c.name);
    setEditCatDesc(c.description || '');
  };

  const handleSaveCategory = async (id: string) => {
    if (!editCatName.trim()) {
      toast.error('Le nom de la catégorie est obligatoire.');
      return;
    }
    setBusyId(id);
    try {
      await needsApi.updateCategory(id, { name: editCatName.trim(), description: editCatDesc.trim() || undefined });
      setEditingCatId(null);
      toast.success('Catégorie mise à jour.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleDeleteCategory = async (c: CategoryResponse) => {
    if (!window.confirm(`Supprimer définitivement la catégorie « ${c.name} » ?`)) {
      return;
    }
    setBusyId(c.id);
    try {
      await needsApi.deleteCategory(c.id);
      toast.success('Catégorie supprimée.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleCategory = async (id: string) => {
    setBusyId(id);
    try {
      await needsApi.toggleCategory(id);
      toast.success('Statut de la catégorie mis à jour.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  // ---------- Users CRUD ----------

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusyId('user-create');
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
      toast.success('Compte utilisateur créé avec succès.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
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
    setBusyId(editingUser.id);
    try {
      await adminApi.updateUser(editingUser.id, {
        firstName: editForm.firstName,
        lastName: editForm.lastName,
        email: editForm.email,
        phone: editForm.phone || undefined,
        role: editForm.role,
      });
      setEditingUser(null);
      toast.success('Compte utilisateur modifié.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleUser = async (userId: string, enabled: boolean) => {
    setBusyId(userId);
    try {
      await adminApi.updateUserEnabled(userId, enabled);
      toast.success(enabled ? 'Compte réactivé.' : 'Compte désactivé.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleResetPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!resetPwdUser) return;
    setBusyId(resetPwdUser.id);
    try {
      await adminApi.resetUserPassword(resetPwdUser.id, resetPwdValue);
      setResetPwdUser(null);
      setResetPwdValue('');
      toast.success('Mot de passe réinitialisé.');
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const handleDeleteUser = async (u: UserResponse) => {
    if (!window.confirm(`Supprimer définitivement le compte de ${u.firstName} ${u.lastName} (${u.email}) ?`)) {
      return;
    }
    setBusyId(u.id);
    try {
      await adminApi.deleteUser(u.id);
      toast.success('Compte utilisateur supprimé.');
      await loadAll();
    } catch (err) {
      toast.error(extractErrorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  const userById = Object.fromEntries(users.map((u) => [u.id, u]));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Console d’Administration</h1>
          <p className="text-xs text-slate-500">
            Validation des structures, gestion des catégories, suivi des dons PayPal, comptes et historique.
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
            Tableau de bord
          </button>
          <button
            onClick={() => setTab('structures')}
            className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 ${
              tab === 'structures' ? 'bg-white text-emerald-700 shadow-sm' : 'text-slate-600'
            }`}
          >
            <Building2 className="h-3.5 w-3.5" />
            Structures & PDF
            {pendingStructuresCount > 0 && (
              <span className="rounded-full bg-amber-500 px-1.5 py-0.5 text-[10px] font-bold text-white">
                {pendingStructuresCount}
              </span>
            )}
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
            Utilisateurs ({userTotal})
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

      {/* TAB 1 : GLOBAL DASHBOARD */}
      {tab === 'dashboard' &&
        (dashboard ? (
          <AnalyticsCharts data={dashboard} />
        ) : (
          <div className="card flex items-center gap-2 text-xs text-slate-500">
            <Loader2 className="h-4 w-4 animate-spin text-emerald-600" />
            Chargement des indicateurs...
          </div>
        ))}

      {/* TAB 2 : VALIDATE BENEFICIARY STRUCTURES */}
      {tab === 'structures' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">
              Validation des structures bénéficiaires & contrôle des justificatifs PDF
            </h2>
            <select
              value={structFilter}
              onChange={(e) => {
                setStructFilter(e.target.value as ValidationStatus | '');
                setStructPage(0);
              }}
              className="input-field !w-52 !py-1.5 !text-xs"
            >
              <option value="PENDING">En attente de validation</option>
              <option value="APPROVED">Structures validées</option>
              <option value="REJECTED">Structures refusées</option>
              <option value="">Toutes les structures</option>
            </select>
          </div>

          {structures.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
              Aucune structure dans cette catégorie pour le moment.
            </div>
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
                          <p className="font-medium text-rose-700">Motif du refus : {s.rejectionReason}</p>
                        )}
                      </div>

                      {s.validationStatus === 'PENDING' && (
                        <div className="flex flex-wrap items-center gap-2">
                          <button
                            onClick={() => handleValidateStructure(s.id, 'APPROVED')}
                            disabled={docs.length === 0 || busyId === s.id}
                            title={
                              docs.length === 0
                                ? 'Au moins 1 justificatif PDF est requis pour approuver'
                                : 'Approuver la structure'
                            }
                            className="btn-primary !px-3 !py-1.5 !text-xs disabled:opacity-50"
                          >
                            {busyId === s.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Check className="h-3.5 w-3.5" />}
                            Approuver
                          </button>
                          <input
                            type="text"
                            value={rejectReasons[s.id] || ''}
                            onChange={(e) =>
                              setRejectReasons((prev) => ({ ...prev, [s.id]: e.target.value }))
                            }
                            placeholder="Motif en cas de refus..."
                            className="input-field !w-48 !py-1.5 !text-xs"
                          />
                          <button
                            onClick={() => handleValidateStructure(s.id, 'REJECTED')}
                            disabled={busyId === s.id}
                            className="btn-secondary !px-3 !py-1.5 !text-xs !text-rose-600"
                          >
                            <X className="h-3.5 w-3.5" />
                            Refuser
                          </button>
                        </div>
                      )}
                    </div>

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
          <PaginationBar
            page={structPage}
            size={structSize}
            totalElements={structTotal}
            totalPages={structTotalPages}
            onPageChange={setStructPage}
            onSizeChange={(next) => {
              setStructSize(next);
              setStructPage(0);
            }}
          />
        </div>
      )}

      {/* TAB 3 : CATEGORIES (CRUD COMPLET) & PAYPAL SUPERVISION ENRICHIE */}
      {tab === 'categories' && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="card space-y-4 lg:col-span-5">
            <h2 className="text-base font-bold text-slate-900">Gestion des catégories</h2>
            <form onSubmit={handleCreateCategory} className="space-y-2.5">
              <input
                type="text"
                required
                value={newCatName}
                onChange={(e) => setNewCatName(e.target.value)}
                placeholder="Nom de la nouvelle catégorie *"
                className="input-field !text-xs"
              />
              <input
                type="text"
                value={newCatDesc}
                onChange={(e) => setNewCatDesc(e.target.value)}
                placeholder="Description courte (optionnel)"
                className="input-field !text-xs"
              />
              <button
                type="submit"
                disabled={busyId === 'cat-create'}
                className="btn-primary w-full !py-1.5 !text-xs"
              >
                {busyId === 'cat-create' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Plus className="h-3.5 w-3.5" />}
                Ajouter la catégorie
              </button>
            </form>

            <div className="divide-y divide-slate-100 text-xs">
              {categories.map((c) => (
                <div key={c.id} className="py-2.5">
                  {editingCatId === c.id ? (
                    <div className="space-y-2 rounded-lg bg-slate-50 p-2.5">
                      <input
                        type="text"
                        value={editCatName}
                        onChange={(e) => setEditCatName(e.target.value)}
                        className="input-field !py-1 !text-xs"
                        placeholder="Nom *"
                      />
                      <input
                        type="text"
                        value={editCatDesc}
                        onChange={(e) => setEditCatDesc(e.target.value)}
                        className="input-field !py-1 !text-xs"
                        placeholder="Description"
                      />
                      <div className="flex justify-end gap-1.5">
                        <button
                          type="button"
                          onClick={() => setEditingCatId(null)}
                          className="btn-secondary !px-2.5 !py-1 !text-xs"
                        >
                          Annuler
                        </button>
                        <button
                          type="button"
                          disabled={busyId === c.id}
                          onClick={() => handleSaveCategory(c.id)}
                          className="btn-primary !px-2.5 !py-1 !text-xs"
                        >
                          Enregistrer
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div className="flex items-center justify-between gap-2">
                      <div className="min-w-0">
                        <p className="font-semibold text-slate-800">{c.name}</p>
                        {c.description && <p className="truncate text-[11px] text-slate-500">{c.description}</p>}
                      </div>
                      <div className="flex shrink-0 items-center gap-1">
                        <button
                          type="button"
                          disabled={busyId === c.id}
                          onClick={() => handleToggleCategory(c.id)}
                          className={`rounded-lg px-2 py-1 text-[11px] font-semibold ${
                            c.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-500'
                          }`}
                        >
                          {c.active ? 'Active' : 'Désactivée'}
                        </button>
                        <button
                          type="button"
                          onClick={() => startEditCategory(c)}
                          className="rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
                          title="Modifier cette catégorie"
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          disabled={busyId === c.id}
                          onClick={() => handleDeleteCategory(c)}
                          className="rounded-lg p-1.5 text-rose-600 hover:bg-rose-50"
                          title="Supprimer cette catégorie"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
            <PaginationBar
              page={catPage}
              size={catSize}
              totalElements={catTotal}
              totalPages={catTotalPages}
              onPageChange={setCatPage}
              onSizeChange={(next) => {
                setCatSize(next);
                setCatPage(0);
              }}
            />
          </div>

          <div className="card space-y-4 lg:col-span-7">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-base font-bold text-slate-900">Supervision des transactions PayPal</h2>
              <span className="text-xs text-slate-500">{paypalTotal} transaction(s)</span>
            </div>

            <div className="flex flex-wrap gap-2">
              <div className="relative flex-1">
                <Search className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-400" />
                <input
                  type="text"
                  value={paypalSearch}
                  onChange={(e) => {
                    setPaypalSearch(e.target.value);
                    setPaypalPage(0);
                  }}
                  placeholder="Rechercher par donateur, école, besoin ou n° de reçu..."
                  className="input-field !pl-8 !py-1.5 !text-xs"
                />
              </div>
              <select
                value={paypalStatusFilter}
                onChange={(e) => {
                  setPaypalStatusFilter(e.target.value as PayPalDonationStatus | '');
                  setPaypalPage(0);
                }}
                className="input-field !w-40 !py-1.5 !text-xs"
              >
                <option value="">Tous les statuts</option>
                <option value="COMPLETED">Confirmé</option>
                <option value="PENDING">En attente</option>
                <option value="INITIATED">Initié</option>
                <option value="FAILED">Échoué</option>
                <option value="REFUNDED">Remboursé</option>
              </select>
            </div>

            {paypalTx.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
                Aucune transaction PayPal ne correspond à votre recherche.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-slate-200 text-slate-500">
                    <tr>
                      <th className="py-2 pr-3">Date</th>
                      <th className="py-2 pr-3">Donateur</th>
                      <th className="py-2 pr-3">Bénéficiaire / Besoin</th>
                      <th className="py-2 pr-3">Montant</th>
                      <th className="py-2 pr-3">Statut</th>
                      <th className="py-2 pr-3">Reçu</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {paypalTx.map((tx) => {
                      const dt = tx.paidAt || tx.createdAt;
                      const fallbackUser = tx.donorId ? userById[tx.donorId] : undefined;
                      const donorDisplayName =
                        tx.donorName || (fallbackUser ? `${fallbackUser.firstName} ${fallbackUser.lastName}` : 'Donateur');
                      const donorDisplayEmail = tx.donorEmail || fallbackUser?.email || null;
                      return (
                        <tr key={tx.id}>
                          <td className="whitespace-nowrap py-2.5 pr-3 text-slate-500">
                            {dt ? new Date(dt).toLocaleDateString('fr-FR') : '—'}
                          </td>
                          <td className="py-2.5 pr-3">
                            <p className="font-semibold text-slate-800">{donorDisplayName}</p>
                            {donorDisplayEmail && <p className="text-[11px] text-slate-500">{donorDisplayEmail}</p>}
                          </td>
                          <td className="py-2.5 pr-3">
                            {tx.needId ? (
                              <>
                                <p className="font-medium text-slate-800">{tx.needTitle || 'Besoin scolaire'}</p>
                                <p className="text-[11px] text-emerald-700">
                                  {tx.beneficiaryName || 'Structure partenaire'}
                                </p>
                              </>
                            ) : (
                              <span className="text-slate-600">Fonds solidaire général</span>
                            )}
                          </td>
                          <td className="whitespace-nowrap py-2.5 pr-3">
                            <p className="font-semibold text-slate-900">
                              {tx.amount} {tx.currency}
                            </p>
                            {tx.equivalentMad && (
                              <p className="text-[11px] text-slate-500">≈ {tx.equivalentMad} MAD</p>
                            )}
                          </td>
                          <td className="py-2.5 pr-3">
                            <StatusBadge value={tx.status} />
                          </td>
                          <td className="py-2.5 pr-3">
                            {tx.receiptId ? (
                              <button
                                type="button"
                                onClick={() => donationsApi.downloadReceiptPdf(tx.receiptId!, tx.receiptNumber)}
                                className="inline-flex items-center gap-1 font-semibold text-emerald-700 hover:underline"
                                title="Télécharger le reçu PDF"
                              >
                                <FileDown className="h-3.5 w-3.5" />
                                {tx.receiptNumber || 'PDF'}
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
        </div>
      )}

      {/* TAB 4 : USERS CRUD */}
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

          <div className="flex flex-wrap gap-3">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={userSearch}
                onChange={(e) => {
                  setUserSearch(e.target.value);
                  setUserPage(0);
                }}
                placeholder="Rechercher par nom, prénom ou e-mail..."
                className="input-field !pl-9 !text-xs"
              />
            </div>
            <select
              value={userRoleFilter}
              onChange={(e) => {
                setUserRoleFilter(e.target.value as Role | '');
                setUserPage(0);
              }}
              className="input-field !w-52 !text-xs"
            >
              <option value="">Tous les rôles</option>
              <option value="DONOR">Donateur</option>
              <option value="BENEFICIARY">Structure bénéficiaire</option>
              <option value="LOGISTICS">Responsable logistique</option>
              <option value="ADMIN">Administrateur</option>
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
                          disabled={isSelf || busyId === u.id}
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
                            disabled={isSelf || busyId === u.id}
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
          <PaginationBar
            page={userPage}
            size={userSize}
            totalElements={userTotal}
            totalPages={userTotalPages}
            onPageChange={setUserPage}
            onSizeChange={(next) => {
              setUserSize(next);
              setUserPage(0);
            }}
          />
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
                  <option value="DONOR">Donateur</option>
                  <option value="BENEFICIARY">Structure bénéficiaire</option>
                  <option value="LOGISTICS">Responsable logistique</option>
                  <option value="ADMIN">Administrateur</option>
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
                <input
                  type="text"
                  placeholder="Adresse complète (localisation Google Maps)"
                  value={createForm.address}
                  onChange={(e) => setCreateForm({ ...createForm, address: e.target.value })}
                  className="input-field"
                />
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setShowCreateModal(false)} className="btn-secondary !text-xs">
                Annuler
              </button>
              <button type="submit" disabled={busyId === 'user-create'} className="btn-primary !text-xs">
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
                <label className="mb-1 block text-xs font-medium text-slate-700">Rôle *</label>
                <select
                  value={editForm.role}
                  disabled={editingUser.role === 'BENEFICIARY'}
                  onChange={(e) => setEditForm({ ...editForm, role: e.target.value as Role })}
                  className="input-field disabled:opacity-60"
                >
                  <option value="DONOR">Donateur</option>
                  {editingUser.role === 'BENEFICIARY' && <option value="BENEFICIARY">Structure bénéficiaire</option>}
                  <option value="LOGISTICS">Responsable logistique</option>
                  <option value="ADMIN">Administrateur</option>
                </select>
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setEditingUser(null)} className="btn-secondary !text-xs">
                Annuler
              </button>
              <button type="submit" disabled={busyId === editingUser.id} className="btn-primary !text-xs">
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
              <button type="submit" disabled={busyId === resetPwdUser.id} className="btn-primary !text-xs">
                Valider
              </button>
            </div>
          </form>
        </div>
      )}

      {/* TAB 5 : AUDIT LOGS */}
      {tab === 'audit' && (
        <div className="card space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-base font-bold text-slate-900">Historique des opérations et validations</h2>
            <div className="flex items-center gap-2">
              <select
                value={auditFilter}
                onChange={(e) => {
                  setAuditFilter(e.target.value);
                  setAuditPage(0);
                }}
                className="input-field !w-56 !py-1.5 !text-xs"
              >
                <option value="">Toutes les opérations</option>
                <option value="BENEFICIARY_STRUCTURE">Structures bénéficiaires</option>
                <option value="PAYPAL_DONATION">Transactions PayPal</option>
                <option value="MATERIAL_DONATION">Dons matériels</option>
                <option value="DISTRIBUTION">Distributions & Réceptions</option>
              </select>
              <button
                onClick={() => analyticsApi.exportAuditCsv()}
                className="btn-secondary !py-1.5 !text-xs"
                title="Exporter au format Excel (CSV séparé par points-virgules)"
              >
                <FileSpreadsheet className="h-3.5 w-3.5" />
                Exporter Excel (CSV)
              </button>
            </div>
          </div>

          {auditLogs.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 p-8 text-center text-xs text-slate-500">
              Aucune opération enregistrée dans le journal.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-slate-200 text-slate-500">
                  <tr>
                    <th className="py-2 pr-3">Date & Heure</th>
                    <th className="py-2 pr-3">Type</th>
                    <th className="py-2 pr-3">Évolution</th>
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
                        {ENTITY_LABELS[log.entityType] || log.entityType}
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
          <PaginationBar
            page={auditPage}
            size={auditSize}
            totalElements={auditTotal}
            totalPages={auditTotalPages}
            onPageChange={setAuditPage}
            onSizeChange={(next) => {
              setAuditSize(next);
              setAuditPage(0);
            }}
          />
        </div>
      )}
    </div>
  );
};
