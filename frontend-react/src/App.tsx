import React from 'react';
import { BrowserRouter, Link, Navigate, Route, Routes, useParams } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { GlobalLoadingBar } from './components/GlobalLoadingBar';
import { Navbar } from './components/Navbar';
import { ProtectedRoute } from './components/ProtectedRoute';
import { VisitorCatalogPage } from './pages/VisitorCatalogPage';
import { StructuresDirectoryPage } from './pages/StructuresDirectoryPage';
import { StructureDetailPage } from './pages/StructureDetailPage';
import { AboutFaqPage } from './pages/AboutFaqPage';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import { DonorSpacePage } from './pages/DonorSpacePage';
import { BeneficiarySpacePage } from './pages/BeneficiarySpacePage';
import { LogisticsSpacePage } from './pages/LogisticsSpacePage';
import { AdminSpacePage } from './pages/AdminSpacePage';
import { AccountPage } from './pages/AccountPage';

/** Empeche une structure beneficiaire de consulter les besoins ou informations des autres associations. */
const NonBeneficiaryRoute: React.FC<{ children: React.ReactElement }> = ({ children }) => {
  const { user } = useAuth();
  if (user?.role === 'BENEFICIARY') {
    return <Navigate to="/beneficiary" replace />;
  }
  return children;
};

/** Une structure beneficiaire ne peut jamais consulter la fiche d'une autre association/ecole. */
const StructureDetailRoute: React.FC = () => {
  const { user } = useAuth();
  const { id } = useParams<{ id: string }>();
  if (user?.role === 'BENEFICIARY' && user.structure?.id !== id) {
    return <Navigate to="/beneficiary" replace />;
  }
  return <StructureDetailPage />;
};

const AppFooter: React.FC = () => {
  const { user } = useAuth();
  const isBeneficiary = user?.role === 'BENEFICIARY';
  return (
    <footer className="border-t border-slate-200 bg-white py-4 text-center text-xs text-slate-500">
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-center gap-x-4 gap-y-1 px-4">
        <span>MadrassaSolidarité • Plateforme de solidarité scolaire & financement transparent</span>
        {!isBeneficiary && (
          <>
            <span className="text-slate-300">•</span>
            <Link to="/structures" className="font-medium text-emerald-700 hover:underline">
              Écoles & Associations
            </Link>
          </>
        )}
        <span className="text-slate-300">•</span>
        <Link to="/about" className="font-medium text-emerald-700 hover:underline">
          À propos & FAQ
        </Link>
      </div>
    </footer>
  );
};

export const App: React.FC = () => {
  return (
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter>
          <GlobalLoadingBar />
          <div className="flex min-h-screen flex-col">
            <Navbar />
            <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6">
              <Routes>
                {/* Espace Visiteur / Donateur (masque aux autres structures beneficiaires) */}
                <Route
                  path="/"
                  element={
                    <NonBeneficiaryRoute>
                      <VisitorCatalogPage />
                    </NonBeneficiaryRoute>
                  }
                />
                <Route
                  path="/structures"
                  element={
                    <NonBeneficiaryRoute>
                      <StructuresDirectoryPage />
                    </NonBeneficiaryRoute>
                  }
                />
                <Route path="/structures/:id" element={<StructureDetailRoute />} />
                <Route path="/about" element={<AboutFaqPage />} />
                <Route path="/login" element={<LoginPage />} />
                <Route path="/register" element={<RegisterPage />} />

                {/* Mon compte (tous les utilisateurs connectes) */}
                <Route
                  path="/account"
                  element={
                    <ProtectedRoute roles={['DONOR', 'BENEFICIARY', 'LOGISTICS', 'ADMIN']}>
                      <AccountPage />
                    </ProtectedRoute>
                  }
                />

                {/* Espace Donateur */}
                <Route
                  path="/donor"
                  element={
                    <ProtectedRoute roles={['DONOR']}>
                      <DonorSpacePage />
                    </ProtectedRoute>
                  }
                />

                {/* Espace Structure Beneficiaire */}
                <Route
                  path="/beneficiary"
                  element={
                    <ProtectedRoute roles={['BENEFICIARY']}>
                      <BeneficiarySpacePage />
                    </ProtectedRoute>
                  }
                />

                {/* Espace Responsable Logistique */}
                <Route
                  path="/logistics"
                  element={
                    <ProtectedRoute roles={['LOGISTICS', 'ADMIN']}>
                      <LogisticsSpacePage />
                    </ProtectedRoute>
                  }
                />

                {/* Espace Administrateur */}
                <Route
                  path="/admin"
                  element={
                    <ProtectedRoute roles={['ADMIN']}>
                      <AdminSpacePage />
                    </ProtectedRoute>
                  }
                />

                <Route path="*" element={<Navigate to="/" replace />} />
              </Routes>
            </main>

            <AppFooter />
          </div>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
};
