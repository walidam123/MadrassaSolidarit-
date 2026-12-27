import React from 'react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { Download } from 'lucide-react';
import type { DashboardResponse } from '../types';
import { analyticsApi } from '../api/services';

const PIE_COLORS = ['#3b82f6', '#f59e0b', '#10b981'];

export const AnalyticsCharts: React.FC<{ data: DashboardResponse }> = ({ data }) => {
  const statusPie = [
    { name: 'Ouverts', value: data.openNeeds },
    { name: 'Partiellement couverts', value: data.partiallyCoveredNeeds },
    { name: 'Satisfaits', value: data.satisfiedNeeds },
  ];

  return (
    <div className="space-y-6">
      {/* KPI Cards */}
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <div className="card">
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Besoins scolaires</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{data.totalNeeds}</p>
          <p className="mt-1 text-xs text-emerald-600">
            {data.satisfiedNeeds} satisfaits • {data.partiallyCoveredNeeds} partiels
          </p>
        </div>
        <div className="card">
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Collecté via PayPal</p>
          <p className="mt-1 text-2xl font-bold text-emerald-700">
            {Number(data.totalPaypalAmountMad || 0).toLocaleString('fr-FR')} MAD
          </p>
          <p className="mt-1 text-xs text-slate-500">{data.completedPaypalDonations} transactions validées</p>
        </div>
        <div className="card">
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Matériel mobilisé</p>
          <p className="mt-1 text-2xl font-bold text-indigo-700">{data.totalMaterialUnits} unités</p>
          <p className="mt-1 text-xs text-slate-500">{data.acceptedMaterialDonations} dons matériels acceptés</p>
        </div>
        <div className="card">
          <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Impact terrain</p>
          <p className="mt-1 text-2xl font-bold text-slate-900">{data.confirmedDeliveries} livraisons</p>
          <p className="mt-1 text-xs text-slate-500">{data.validatedStructures} structures approuvées</p>
        </div>
      </div>

      {/* Export Actions */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50/70 px-4 py-3">
        <p className="text-xs text-emerald-900">
          <strong>Reporting associatif (RF-30) :</strong> exportez les indicateurs quotidiens et le journal d’audit
          immuable au format CSV (compatible Excel UTF-8).
        </p>
        <div className="flex flex-wrap gap-2">
          <button onClick={() => analyticsApi.exportMetricsCsv()} className="btn-secondary !py-1.5 !text-xs">
            <Download className="h-3.5 w-3.5" />
            Exporter Métriques CSV
          </button>
          <button onClick={() => analyticsApi.exportAuditCsv()} className="btn-primary !py-1.5 !text-xs">
            <Download className="h-3.5 w-3.5" />
            Exporter Audit CSV
          </button>
        </div>
      </div>

      {/* Charts Grid */}
      <div className="grid gap-6 lg:grid-cols-2">
        <div className="card">
          <h3 className="mb-3 text-sm font-semibold text-slate-800">Besoins & unités couvertes par catégorie</h3>
          <div className="h-64">
            {data.byCategory.length === 0 ? (
              <p className="flex h-full items-center justify-center text-xs text-slate-400">
                Aucune donnée par catégorie pour le moment.
              </p>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.byCategory}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="categoryName" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                  <Bar dataKey="totalNeeds" name="Besoins publiés" fill="#059669" radius={[4, 4, 0, 0]} />
                  <Bar dataKey="coveredUnits" name="Unités couvertes" fill="#6366f1" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="card">
          <h3 className="mb-3 text-sm font-semibold text-slate-800">Répartition géographique par région</h3>
          <div className="h-64">
            {data.byRegion.length === 0 ? (
              <p className="flex h-full items-center justify-center text-xs text-slate-400">
                Aucune donnée régionale pour le moment.
              </p>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.byRegion} layout="vertical">
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis type="number" tick={{ fontSize: 11 }} />
                  <YAxis dataKey="region" type="category" width={130} tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                  <Bar dataKey="openNeeds" name="En attente / partiels" fill="#f59e0b" radius={[0, 4, 4, 0]} />
                  <Bar dataKey="satisfiedNeeds" name="Satisfaits" fill="#10b981" radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="card">
          <h3 className="mb-3 text-sm font-semibold text-slate-800">État global de couverture des demandes</h3>
          <div className="h-64">
            {data.totalNeeds === 0 ? (
              <p className="flex h-full items-center justify-center text-xs text-slate-400">
                Aucun besoin enregistré.
              </p>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={statusPie}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    outerRadius={80}
                    label
                  >
                    {statusPie.map((_, idx) => (
                      <Cell key={idx} fill={PIE_COLORS[idx % PIE_COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>

        <div className="card">
          <h3 className="mb-3 text-sm font-semibold text-slate-800">
            Évolution quotidienne des flux (PayPal MAD & matériel)
          </h3>
          <div className="h-64">
            {data.dailySnapshots.length === 0 ? (
              <p className="flex h-full items-center justify-center text-xs text-slate-400">
                Les snapshots quotidiens apparaîtront dès les premiers dons validés via Kafka.
              </p>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={data.dailySnapshots}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                  <XAxis dataKey="snapshotDate" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                  <Area
                    type="monotone"
                    dataKey="totalPaypalAmount"
                    name="PayPal (MAD)"
                    stroke="#059669"
                    fill="#a7f3d0"
                  />
                  <Area
                    type="monotone"
                    dataKey="totalMaterialUnits"
                    name="Unités matérielles"
                    stroke="#4f46e5"
                    fill="#c7d2fe"
                  />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
