import React from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { BookOpen, HeartHandshake, LayoutDashboard, LogOut, ShieldCheck, Truck, UserCheck, UserCog } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from './StatusBadge';

const ROLE_NAMES: Record<string, string> = {
  DONOR: 'Donateur',
  BENEFICIARY: 'Structure bénéficiaire',
  LOGISTICS: 'Responsable logistique',
  ADMIN: 'Administrateur',
};

export const Navbar: React.FC = () => {
  const { user, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const isActive = (path: string) =>
    location.pathname === path
      ? 'bg-emerald-50 text-emerald-700 font-semibold'
      : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100';

  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-6">
        <Link to="/" className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-600 text-white shadow-sm">
            <BookOpen className="h-5 w-5" />
          </div>
          <div>
            <span className="text-lg font-bold tracking-tight text-slate-900">
              Madrassa<span className="text-emerald-600">Solidarité</span>
            </span>
            <p className="hidden text-[11px] text-slate-500 sm:block">
              Solidarité scolaire & financement transparent
            </p>
          </div>
        </Link>

        <nav className="flex flex-wrap items-center gap-1.5 text-sm">
          <Link to="/" className={`rounded-lg px-3 py-1.5 transition ${isActive('/')}`}>
            Besoins scolaires
          </Link>

          {user?.role === 'DONOR' && (
            <Link to="/donor" className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 transition ${isActive('/donor')}`}>
              <HeartHandshake className="h-4 w-4" />
              Espace Donateur
            </Link>
          )}

          {user?.role === 'BENEFICIARY' && (
            <Link to="/beneficiary" className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 transition ${isActive('/beneficiary')}`}>
              <UserCheck className="h-4 w-4" />
              Espace Structure
            </Link>
          )}

          {(user?.role === 'LOGISTICS' || user?.role === 'ADMIN') && (
            <Link to="/logistics" className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 transition ${isActive('/logistics')}`}>
              <Truck className="h-4 w-4" />
              Logistique
            </Link>
          )}

          {user?.role === 'ADMIN' && (
            <Link to="/admin" className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 transition ${isActive('/admin')}`}>
              <ShieldCheck className="h-4 w-4" />
              Administration
            </Link>
          )}
        </nav>

        <div className="flex items-center gap-2.5">
          {user ? (
            <>
              <Link to="/account" className="hidden text-right hover:opacity-80 sm:block" title="Gérer mon compte">
                <div className="flex items-center justify-end gap-1.5 text-xs font-semibold text-slate-800">
                  <span>
                    {user.firstName} {user.lastName}
                  </span>
                  {user.structure && <StatusBadge value={user.structure.validationStatus} />}
                </div>
                <p className="text-[11px] text-slate-500">{ROLE_NAMES[user.role] || user.role}</p>
              </Link>
              <Link
                to="/account"
                className={`inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs transition ${isActive('/account')}`}
                title="Modifier mon profil et mon mot de passe"
              >
                <UserCog className="h-3.5 w-3.5" />
                <span className="hidden md:inline">Mon compte</span>
              </Link>
              <button onClick={handleLogout} className="btn-secondary !px-3 !py-1.5 !text-xs" title="Se déconnecter">
                <LogOut className="h-3.5 w-3.5" />
                Déconnexion
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn-secondary !px-3.5 !py-1.5 !text-xs">
                Connexion
              </Link>
              <Link to="/register" className="btn-primary !px-3.5 !py-1.5 !text-xs">
                <LayoutDashboard className="h-3.5 w-3.5" />
                S’inscrire
              </Link>
            </>
          )}
        </div>
      </div>
    </header>
  );
};
