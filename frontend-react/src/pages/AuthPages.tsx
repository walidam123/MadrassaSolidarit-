import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Building2, CheckCircle2, FileCheck2, HeartHandshake, KeyRound, UserPlus } from 'lucide-react';
import { authApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { homePathForRole, useAuth } from '../context/AuthContext';
import { StructureMediaManager } from '../components/StructureMediaManager';
import { MOROCCAN_REGIONS, type StructureType } from '../types';

export const LoginPage: React.FC = () => {
  const { setAuthSession } = useAuth();
  const navigate = useNavigate();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const auth = await authApi.login(email, password);
      setAuthSession(auth);
      navigate(homePathForRole(auth.user.role));
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="mx-auto max-w-md space-y-6 pt-4">
      <div className="card space-y-5">
        <div className="space-y-1 text-center">
          <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
            <KeyRound className="h-5 w-5" />
          </div>
          <h1 className="text-xl font-bold text-slate-900">Connexion à votre espace</h1>
          <p className="text-xs text-slate-500">Authentification sécurisée par jeton JWT</p>
        </div>

        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">{error}</div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Adresse e-mail</label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="input-field"
              placeholder="exemple@domaine.ma"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Mot de passe</label>
            <input
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="input-field"
              placeholder="••••••••"
            />
          </div>
          <button type="submit" disabled={loading} className="btn-primary w-full">
            {loading ? 'Connexion en cours...' : 'Se connecter'}
          </button>
        </form>

        <div className="rounded-lg bg-slate-50 p-3 text-[11px] text-slate-600">
          <p className="font-semibold text-slate-700">Comptes de démonstration (dev) :</p>
          <p>• Admin : <code>admin@madrassa.ma</code> / <code>Admin@12345</code></p>
          <p>• Logistique : <code>logistics@madrassa.ma</code> / <code>Logistics@12345</code></p>
        </div>

        <p className="text-center text-xs text-slate-600">
          Pas encore de compte ?{' '}
          <Link to="/register" className="font-semibold text-emerald-700 hover:underline">
            Créer un compte
          </Link>
        </p>
      </div>
    </div>
  );
};

export const RegisterPage: React.FC = () => {
  const { setAuthSession } = useAuth();
  const navigate = useNavigate();

  const [role, setRole] = useState<'DONOR' | 'BENEFICIARY'>('DONOR');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phone, setPhone] = useState('');

  // Champs Structure beneficiaire (CU-04b)
  const [structureName, setStructureName] = useState('');
  const [structureType, setStructureType] = useState<StructureType>('SCHOOL');
  const [region, setRegion] = useState<string>(MOROCCAN_REGIONS[8]);
  const [province, setProvince] = useState('');
  const [city, setCity] = useState('');
  const [address, setAddress] = useState('');
  const [description, setDescription] = useState('');

  // Etape 2 pour BENEFICIARY : depot des justificatifs PDF & photos dans MongoDB GridFS
  const [createdStructureId, setCreatedStructureId] = useState<string | null>(null);
  const [mediaCounts, setMediaCounts] = useState<{ images: number; documents: number }>({
    images: 0,
    documents: 0,
  });

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const auth = await authApi.register({
        firstName,
        lastName,
        email,
        password,
        phone: phone || undefined,
        role,
        structure:
          role === 'BENEFICIARY'
            ? {
                name: structureName,
                type: structureType,
                region,
                province: province || undefined,
                city,
                address: address || undefined,
                description: description || undefined,
              }
            : undefined,
      });
      setAuthSession(auth);
      if (auth.user.role === 'BENEFICIARY' && auth.user.structure?.id) {
        setCreatedStructureId(auth.user.structure.id);
      } else {
        navigate(homePathForRole(auth.user.role));
      }
    } catch (err) {
      setError(extractErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  if (createdStructureId) {
    return (
      <div className="mx-auto max-w-3xl space-y-6 pt-2">
        <div className="card space-y-5">
          <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4">
            <FileCheck2 className="mt-0.5 h-6 w-6 shrink-0 text-emerald-700" />
            <div className="space-y-1 text-xs text-emerald-950">
              <p className="text-sm font-bold">
                Étape 2 / 2 — Dépôt des pièces justificatives PDF & photos de présentation
              </p>
              <p>
                Votre compte pour <strong>{structureName}</strong> est créé. Pour permettre à l’administrateur de
                valider votre établissement, veuillez déposer <strong>au moins un document officiel au format PDF</strong>{' '}
                (récépissé d’association, autorisation ou attestation scolaire) ainsi que des photos de votre structure.
              </p>
            </div>
          </div>

          <StructureMediaManager
            structureId={createdStructureId}
            editable
            onMediaChange={setMediaCounts}
          />

          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 pt-4">
            <button
              type="button"
              onClick={() => navigate('/beneficiary?tab=structure')}
              className="text-xs font-medium text-slate-500 hover:text-slate-800 hover:underline"
            >
              Compléter mes documents plus tard depuis mon espace
            </button>

            <button
              type="button"
              disabled={mediaCounts.documents < 1}
              onClick={() => navigate('/beneficiary')}
              className="btn-primary"
            >
              <CheckCircle2 className="h-4 w-4" />
              Finaliser mon dossier ({mediaCounts.documents} PDF déposé{mediaCounts.documents > 1 ? 's' : ''})
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6 pt-2">
      <div className="card space-y-5">
        <div className="space-y-1 text-center">
          <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
            <UserPlus className="h-5 w-5" />
          </div>
          <h1 className="text-xl font-bold text-slate-900">Rejoindre MadrassaSolidarité</h1>
          <p className="text-xs text-slate-500">
            {role === 'BENEFICIARY'
              ? 'Étape 1 / 2 : Informations du compte & de l’établissement (pièces PDF à l’étape suivante)'
              : 'Choisissez votre profil (RF-01 : inscription différenciée)'}
          </p>
        </div>

        {/* Role Selector */}
        <div className="grid grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => setRole('DONOR')}
            className={`flex items-center justify-center gap-2 rounded-xl border p-3 text-sm font-semibold transition ${
              role === 'DONOR'
                ? 'border-emerald-600 bg-emerald-50 text-emerald-800 ring-2 ring-emerald-500/20'
                : 'border-slate-200 text-slate-600 hover:bg-slate-50'
            }`}
          >
            <HeartHandshake className="h-4 w-4" />
            Donateur (Particulier / RSE)
          </button>
          <button
            type="button"
            onClick={() => setRole('BENEFICIARY')}
            className={`flex items-center justify-center gap-2 rounded-xl border p-3 text-sm font-semibold transition ${
              role === 'BENEFICIARY'
                ? 'border-emerald-600 bg-emerald-50 text-emerald-800 ring-2 ring-emerald-500/20'
                : 'border-slate-200 text-slate-600 hover:bg-slate-50'
            }`}
          >
            <Building2 className="h-4 w-4" />
            École / Association
          </button>
        </div>

        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">{error}</div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Prénom *</label>
              <input
                type="text"
                required
                value={firstName}
                onChange={(e) => setFirstName(e.target.value)}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Nom *</label>
              <input
                type="text"
                required
                value={lastName}
                onChange={(e) => setLastName(e.target.value)}
                className="input-field"
              />
            </div>
          </div>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Adresse e-mail *</label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="input-field"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-700">Téléphone</label>
              <input
                type="tel"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className="input-field"
                placeholder="06..."
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">
              Mot de passe * (min. 8 caractères, 1 majuscule, 1 minuscule, 1 chiffre)
            </label>
            <input
              type="password"
              required
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="input-field"
            />
          </div>

          {role === 'BENEFICIARY' && (
            <div className="space-y-3 rounded-xl border border-amber-200 bg-amber-50/50 p-4">
              <p className="text-xs font-semibold text-amber-900">
                Informations de la structure bénéficiaire (justificatifs PDF et photos demandés à l’étape 2)
              </p>

              <div className="grid gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Nom de l’établissement *</label>
                  <input
                    type="text"
                    required
                    value={structureName}
                    onChange={(e) => setStructureName(e.target.value)}
                    className="input-field"
                    placeholder="École primaire Atlas..."
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Type de structure *</label>
                  <select
                    value={structureType}
                    onChange={(e) => setStructureType(e.target.value as StructureType)}
                    className="input-field"
                  >
                    <option value="SCHOOL">Établissement scolaire</option>
                    <option value="ASSOCIATION">Association partenaire</option>
                  </select>
                </div>
              </div>

              <div className="grid gap-3 sm:grid-cols-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Région *</label>
                  <select value={region} onChange={(e) => setRegion(e.target.value)} className="input-field">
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
                    value={province}
                    onChange={(e) => setProvince(e.target.value)}
                    className="input-field"
                    placeholder="Taroudant..."
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">Ville / Commune *</label>
                  <input
                    type="text"
                    required
                    value={city}
                    onChange={(e) => setCity(e.target.value)}
                    className="input-field"
                  />
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Adresse complète (utilisée pour la localisation Google Maps) *
                </label>
                <input
                  type="text"
                  required
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  className="input-field"
                  placeholder="Ex : 15 Avenue Hassan II, Quartier Talborjt..."
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Présentation de l’école ou de l’association
                </label>
                <textarea
                  rows={2}
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  className="input-field"
                  placeholder="Effectif d’élèves, actions éducatives menées, contexte local..."
                />
              </div>
            </div>
          )}

          <button type="submit" disabled={loading} className="btn-primary w-full">
            {loading
              ? 'Création du compte...'
              : role === 'BENEFICIARY'
              ? 'Continuer vers le dépôt des justificatifs PDF →'
              : 'Créer mon compte'}
          </button>
        </form>

        <p className="text-center text-xs text-slate-600">
          Déjà inscrit ?{' '}
          <Link to="/login" className="font-semibold text-emerald-700 hover:underline">
            Se connecter
          </Link>
        </p>
      </div>
    </div>
  );
};
