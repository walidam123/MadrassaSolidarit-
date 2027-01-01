import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { GlobalLoadingBar } from './components/GlobalLoadingBar';
import { Navbar } from './components/Navbar';
import { ProtectedRoute } from './components/ProtectedRoute';
import { VisitorCatalogPage } from './pages/VisitorCatalogPage';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import { DonorSpacePage } from './pages/DonorSpacePage';
import { BeneficiarySpacePage } from './pages/BeneficiarySpacePage';
import { LogisticsSpacePage } from './pages/LogisticsSpacePage';
import { AdminSpacePage } from './pages/AdminSpacePage';
import { AccountPage } from './pages/AccountPage';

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
                {/* Espace Visiteur (public) */}
                <Route path="/" element={<VisitorCatalogPage />} />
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

            <footer className="border-t border-slate-200 bg-white py-4 text-center text-xs text-slate-500">
              MadrassaSolidarité • Plateforme de solidarité scolaire & financement transparent
            </footer>
          </div>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
};
