import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Building2, KeyRound, Mail, ShieldCheck, UserCog } from 'lucide-react';
import { authApi } from '../api/services';
import { extractErrorMessage } from '../api/http';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from '../components/StatusBadge';

export const AccountPage: React.FC = () => {
  const { user, refreshProfile, setAuthSession } = useAuth();

  const [firstName, setFirstName] = useState(user?.firstName || '');
  const [lastName, setLastName] = useState(user?.lastName || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const [savingInfo, setSavingInfo] = useState(false);

  const [newEmail, setNewEmail] = useState(user?.email || '');
  const [emailPassword, setEmailPassword] = useState('');
  const [savingEmail, setSavingEmail] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [savingPwd, setSavingPwd] = useState(false);

  const [feedback, setFeedback] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  useEffect(() => {
    if (user) {
      setFirstName(user.firstName);
      setLastName(user.lastName);
      setPhone(user.phone || '');
      setNewEmail(user.email);
    }
  }, [user]);

  const handleSaveInfo = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingInfo(true);
    setFeedback(null);
    try {
      await authApi.updateProfile({ firstName, lastName, phone: phone || undefined });
      await refreshProfile();
      setFeedback({ type: 'ok', text: 'Vos coordonnées personnelles ont été mises à jour.' });
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    } finally {
      setSavingInfo(false);
    }
  };

  const handleSaveEmail = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingEmail(true);
    setFeedback(null);
    try {
      const freshAuth = await authApi.changeEmail({ newEmail, currentPassword: emailPassword });
      setAuthSession(freshAuth);
      setEmailPassword('');
      setFeedback({ type: 'ok', text: 'Votre adresse e-mail a été modifiée et votre session a été renouvelée.' });
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    } finally {
      setSavingEmail(false);
    }
  };

  const handleSavePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (newPassword !== confirmPassword) {
      setFeedback({ type: 'err', text: 'La confirmation du nouveau mot de passe ne correspond pas.' });
      return;
    }
    setSavingPwd(true);
    try {
      const freshAuth = await authApi.changePassword({ currentPassword, newPassword });
      setAuthSession(freshAuth);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setFeedback({
        type: 'ok',
        text: 'Mot de passe modifié avec succès ! Toutes vos anciennes sessions ont été révoquées.',
      });
    } catch (err) {
      setFeedback({ type: 'err', text: extractErrorMessage(err) });
    } finally {
      setSavingPwd(false);
    }
  };

  if (!user) return null;

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Mon compte & Sécurité</h1>
          <p className="text-xs text-slate-500">
            Gérez vos coordonnées personnelles, votre adresse de connexion et votre mot de passe.
          </p>
        </div>
        <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs">
          <ShieldCheck className="h-4 w-4 text-emerald-600" />
          <span className="font-semibold text-slate-700">Rôle : {user.role}</span>
          {user.structure && <StatusBadge value={user.structure.validationStatus} />}
        </div>
      </div>

      {user.role === 'BENEFICIARY' && user.structure && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 p-4 text-xs text-emerald-950">
          <div className="flex items-center gap-2.5">
            <Building2 className="h-5 w-5 text-emerald-700" />
            <div>
              <p className="font-bold">Structure rattachée : {user.structure.name}</p>
              <p className="text-emerald-800">
                Pour modifier les informations de votre établissement, ses photos ou ses justificatifs PDF, accédez à
                votre espace structure.
              </p>
            </div>
          </div>
          <Link to="/beneficiary?tab=structure" className="btn-primary !py-1.5 !text-xs">
            Gérer ma structure & mes PDF
          </Link>
        </div>
      )}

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

      <div className="grid gap-6 lg:grid-cols-2">
        {/* Carte 1 : Informations personnelles */}
        <form onSubmit={handleSaveInfo} className="card space-y-4">
          <div className="flex items-center gap-2">
            <UserCog className="h-4 w-4 text-emerald-600" />
            <h2 className="text-base font-bold text-slate-900">Informations personnelles</h2>
          </div>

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

          <button type="submit" disabled={savingInfo} className="btn-primary">
            {savingInfo ? 'Enregistrement...' : 'Enregistrer mes coordonnées'}
          </button>
        </form>

        {/* Carte 2 : Changement d'adresse e-mail */}
        <form onSubmit={handleSaveEmail} className="card space-y-4">
          <div className="flex items-center gap-2">
            <Mail className="h-4 w-4 text-emerald-600" />
            <h2 className="text-base font-bold text-slate-900">Adresse e-mail de connexion</h2>
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Nouvelle adresse e-mail *</label>
            <input
              type="email"
              required
              value={newEmail}
              onChange={(e) => setNewEmail(e.target.value)}
              className="input-field"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">
              Mot de passe actuel (confirmation de sécurité) *
            </label>
            <input
              type="password"
              required
              value={emailPassword}
              onChange={(e) => setEmailPassword(e.target.value)}
              className="input-field"
              placeholder="••••••••"
            />
          </div>

          <button type="submit" disabled={savingEmail} className="btn-secondary">
            {savingEmail ? 'Vérification...' : 'Mettre à jour mon e-mail'}
          </button>
        </form>
      </div>

      {/* Carte 3 : Changement de mot de passe */}
      <form onSubmit={handleSavePassword} className="card space-y-4">
        <div className="flex items-center gap-2">
          <KeyRound className="h-4 w-4 text-emerald-600" />
          <h2 className="text-base font-bold text-slate-900">Modifier mon mot de passe</h2>
        </div>
        <p className="text-xs text-slate-500">
          Exigence de sécurité : au moins 8 caractères comprenant une majuscule, une minuscule et un chiffre.
        </p>

        <div className="grid gap-3 sm:grid-cols-3">
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Mot de passe actuel *</label>
            <input
              type="password"
              required
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              className="input-field"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Nouveau mot de passe *</label>
            <input
              type="password"
              required
              minLength={8}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              className="input-field"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-700">Confirmer le nouveau mot de passe *</label>
            <input
              type="password"
              required
              minLength={8}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="input-field"
            />
          </div>
        </div>

        <button type="submit" disabled={savingPwd} className="btn-primary">
          {savingPwd ? 'Modification en cours...' : 'Changer mon mot de passe'}
        </button>
      </form>
    </div>
  );
};
