import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import {
  BookOpen,
  Building2,
  HeartHandshake,
  HelpCircle,
  LayoutDashboard,
  LogOut,
  Menu,
  ShieldCheck,
  Truck,
  UserCheck,
  UserCog,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { StatusBadge } from './StatusBadge';

const ROLE_NAMES: Record<string, string> = {
  DONOR: 'Donateur',
  BENEFICIARY: 'Structure',
  LOGISTICS: 'Logistique',
  ADMIN: 'Admin',
};

export const Navbar: React.FC = () => {
  const { user, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const isBeneficiary = user?.role === 'BENEFICIARY';
  const brandTarget = isBeneficiary ? '/beneficiary' : '/';

  const isActive = (path: string) =>
    (path === '/' ? location.pathname === '/' : location.pathname.startsWith(path))
      ? 'bg-emerald-50 text-emerald-700 font-semibold'
      : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100';

  const handleLogout = async () => {
    setMobileOpen(false);
    await logout();
    navigate('/');
  };

  const navItems: Array<{ to: string; label: string; icon?: React.ReactNode }> = [];

  // Les structures beneficiaires ne consultent pas les besoins ni les infos des autres associations
  if (!isBeneficiary) {
    navItems.push({ to: '/', label: 'Besoins' });
    navItems.push({
      to: '/structures',
      label: 'Écoles & Associations',
      icon: <Building2 className="h-3.5 w-3.5" />,
    });
  }

  if (user?.role === 'DONOR') {
    navItems.push({
      to: '/donor',
      label: 'Espace Donateur',
      icon: <HeartHandshake className="h-3.5 w-3.5" />,
    });
  }
  if (user?.role === 'BENEFICIARY') {
    navItems.push({
      to: '/beneficiary',
      label: 'Espace Structure',
      icon: <UserCheck className="h-3.5 w-3.5" />,
    });
  }
  if (user?.role === 'LOGISTICS' || user?.role === 'ADMIN') {
    navItems.push({
      to: '/logistics',
      label: 'Logistique',
      icon: <Truck className="h-3.5 w-3.5" />,
    });
  }
  if (user?.role === 'ADMIN') {
    navItems.push({
      to: '/admin',
      label: 'Administration',
      icon: <ShieldCheck className="h-3.5 w-3.5" />,
    });
  }

  navItems.push({
    to: '/about',
    label: 'À propos & FAQ',
    icon: <HelpCircle className="h-3.5 w-3.5" />,
  });

  const initials = user
    ? `${user.firstName?.[0] || ''}${user.lastName?.[0] || ''}`.toUpperCase() || 'U'
    : '';

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-3 px-4 sm:px-6">
        {/* Marque */}
        <Link to={brandTarget} className="flex shrink-0 items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-600 text-white shadow-sm">
            <BookOpen className="h-5 w-5" />
          </div>
          <div className="leading-tight">
            <span className="text-base font-bold tracking-tight text-slate-900">
              Madrassa<span className="text-emerald-600">Solidarité</span>
            </span>
            <p className="hidden text-[10px] text-slate-500 xl:block">
              Solidarité scolaire & financement transparent
            </p>
          </div>
        </Link>

        {/* Navigation principale sur une seule ligne (desktop) */}
        <nav className="hidden items-center gap-1 text-[13px] lg:flex">
          {navItems.map((item) => (
            <Link
              key={item.to}
              to={item.to}
              className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-lg px-2.5 py-1.5 transition ${isActive(item.to)}`}
            >
              {item.icon}
              <span>{item.label}</span>
            </Link>
          ))}
        </nav>

        {/* Actions compte / authentification */}
        <div className="flex shrink-0 items-center gap-2">
          {user ? (
            <>
              <Link
                to="/account"
                className={`hidden items-center gap-2 rounded-full border border-slate-200 bg-slate-50/80 py-1 pl-1.5 pr-3 transition hover:border-emerald-300 hover:bg-emerald-50/40 sm:inline-flex ${
                  location.pathname === '/account' ? 'border-emerald-400 bg-emerald-50/60' : ''
                }`}
                title="Gérer mon profil et mon mot de passe"
              >
                <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-emerald-600 text-[11px] font-bold text-white">
                  {initials}
                </span>
                <div className="max-w-[140px] leading-tight">
                  <p className="truncate text-xs font-semibold text-slate-800">
                    {user.firstName} {user.lastName}
                  </p>
                  <p className="text-[10px] text-slate-500">{ROLE_NAMES[user.role] || user.role}</p>
                </div>
                {user.structure && (
                  <span className="hidden xl:inline-flex">
                    <StatusBadge value={user.structure.validationStatus} />
                  </span>
                )}
                <UserCog className="h-3.5 w-3.5 text-slate-400" />
              </Link>

              <Link
                to="/account"
                className="inline-flex items-center justify-center rounded-lg border border-slate-200 p-2 text-slate-600 hover:bg-slate-100 sm:hidden"
                title="Mon compte"
              >
                <UserCog className="h-4 w-4" />
              </Link>

              <button
                onClick={handleLogout}
                className="btn-secondary whitespace-nowrap !px-2.5 !py-1.5 !text-xs"
                title="Se déconnecter"
              >
                <LogOut className="h-3.5 w-3.5" />
                <span className="hidden md:inline">Déconnexion</span>
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn-secondary whitespace-nowrap !px-3 !py-1.5 !text-xs">
                Connexion
              </Link>
              <Link to="/register" className="btn-primary whitespace-nowrap !px-3 !py-1.5 !text-xs">
                <LayoutDashboard className="h-3.5 w-3.5" />
                S’inscrire
              </Link>
            </>
          )}

          {/* Bouton menu mobile */}
          <button
            type="button"
            onClick={() => setMobileOpen((o) => !o)}
            className="inline-flex items-center justify-center rounded-lg border border-slate-200 p-2 text-slate-600 hover:bg-slate-100 lg:hidden"
            aria-label="Ouvrir le menu"
          >
            {mobileOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
          </button>
        </div>
      </div>

      {/* Menu deroulant mobile / tablette */}
      {mobileOpen && (
        <div className="border-t border-slate-200 bg-white px-4 py-3 lg:hidden">
          <nav className="flex flex-col gap-1 text-sm">
            {navItems.map((item) => (
              <Link
                key={item.to}
                to={item.to}
                onClick={() => setMobileOpen(false)}
                className={`inline-flex items-center gap-2 rounded-lg px-3 py-2 transition ${isActive(item.to)}`}
              >
                {item.icon}
                <span>{item.label}</span>
              </Link>
            ))}
          </nav>
        </div>
      )}
    </header>
  );
};
