import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BookOpen,
  Building2,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  CreditCard,
  HelpCircle,
  HeartHandshake,
  Lock,
  Search,
  ShieldCheck,
  Sparkles,
  Truck,
} from 'lucide-react';
import { analyticsApi } from '../api/services';
import { homePathForRole, useAuth } from '../context/AuthContext';
import type { PublicImpactSummary } from '../types';

type FaqCategory = 'ALL' | 'PLATEFORME' | 'DONATEURS' | 'STRUCTURES' | 'LOGISTIQUE';

interface FaqItem {
  id: number;
  category: Exclude<FaqCategory, 'ALL'>;
  categoryLabel: string;
  question: string;
  answer: string;
}

const FAQ_ITEMS: FaqItem[] = [
  {
    id: 1,
    category: 'PLATEFORME',
    categoryLabel: 'Plateforme',
    question: 'Qu’est-ce que MadrassaSolidarité et quel est son objectif ?',
    answer:
      'MadrassaSolidarité est une plateforme numérique dédiée à la solidarité scolaire au Maroc. Elle met en relation directe les écoles publiques et associations éducatives vérifiées avec des donateurs particuliers ou entreprises (RSE) afin de couvrir leurs besoins en fournitures, manuels, mobilier et matériel informatique, en toute transparence.',
  },
  {
    id: 2,
    category: 'STRUCTURES',
    categoryLabel: 'Écoles & Associations',
    question: 'Qui peut inscrire un établissement et publier des besoins ?',
    answer:
      'Tout établissement scolaire public ou association éducative légalement constituée au Maroc peut créer un compte « Structure bénéficiaire ». Lors de l’inscription, la structure renseigne ses coordonnées, son adresse exacte (localisable sur Google Maps), ses photos de présentation et dépose au moins un justificatif officiel au format PDF.',
  },
  {
    id: 3,
    category: 'STRUCTURES',
    categoryLabel: 'Écoles & Associations',
    question: 'Comment les écoles et associations sont-elles vérifiées avant d’être publiées ?',
    answer:
      'Chaque nouvelle structure démarre au statut « En attente ». Un administrateur examine les justificatifs officiels PDF déposés (récépissé d’association, attestation ou autorisation d’établissement). Tant que le dossier n’est pas approuvé (« Validée »), la structure ne peut pas publier de besoins ni apparaître dans l’annuaire public.',
  },
  {
    id: 4,
    category: 'DONATEURS',
    categoryLabel: 'Donateurs & PayPal',
    question: 'Quelle est la différence entre un don matériel et un don financier PayPal ?',
    answer:
      'Le don matériel consiste à offrir directement des biens (cartables, livres, chaises, ordinateurs neufs ou en bon état) avec photo du lot ; il est ensuite collecté puis livré par notre équipe logistique. Le don financier via PayPal permet de financer rapidement un besoin éligible ou le fonds solidaire général, en EUR ou en USD, avec génération immédiate d’un reçu PDF officiel.',
  },
  {
    id: 5,
    category: 'DONATEURS',
    categoryLabel: 'Donateurs & PayPal',
    question: 'Puis-je faire un don libre sans cibler un besoin précis ?',
    answer:
      'Oui ! En don financier, vous pouvez choisir le « Fonds solidaire général » qui soutient les besoins prioritaires des écoles validées. En don matériel, vous pouvez également proposer un don libre en sélectionnant simplement la catégorie de matériel ; si vous répondez à un besoin existant, la catégorie est héritée automatiquement.',
  },
  {
    id: 6,
    category: 'DONATEURS',
    categoryLabel: 'Donateurs & PayPal',
    question: 'Comment les paiements par PayPal sont-ils sécurisés ?',
    answer:
      'Les paiements sont traités exclusivement sur l’infrastructure sécurisée de PayPal (Orders v2) avec validation et capture côté serveur. MadrassaSolidarité ne collecte ni ne stocke aucune coordonnée bancaire ou numéro de carte. De plus, chaque commande dispose d’une protection contre les doubles débits (idempotence).',
  },
  {
    id: 7,
    category: 'DONATEURS',
    categoryLabel: 'Donateurs & PayPal',
    question: 'Comment obtenir et vérifier l’authenticité de mon reçu officiel PDF ?',
    answer:
      'Dès que votre don PayPal est confirmé, un reçu officiel PDF numéroté (ex. MS-2026-XXXXXXXX) est disponible dans votre espace « Mes Contributions ». Ce document comporte un QR code de vérification permettant de contrôler instantanément son authenticité, son montant et sa date d’émission sans exposer vos données sensibles.',
  },
  {
    id: 8,
    category: 'LOGISTIQUE',
    categoryLabel: 'Logistique & Sécurité',
    question: 'Comment se déroulent la collecte et la distribution d’un don matériel ?',
    answer:
      'Chaque don matériel suit un circuit clair et traçable en 5 étapes : Proposé → Accepté par la logistique → En collecte (planifié dans une tournée) → Collecté (en stock) → Distribué. Un même lot collecté peut même être réparti partiellement entre plusieurs établissements selon leurs besoins réels, avec mise à jour automatique du stock restant.',
  },
  {
    id: 9,
    category: 'LOGISTIQUE',
    categoryLabel: 'Logistique & Sécurité',
    question: 'Comment savoir que mon don a bien été reçu par l’école bénéficiaire ?',
    answer:
      'Une fois le lot livré, seule la structure bénéficiaire destinataire est autorisée à confirmer la réception en indiquant la quantité réellement reçue et un commentaire éventuel. Cette confirmation met automatiquement à jour la progression du besoin scolaire, le statut du don et le journal d’audit.',
  },
  {
    id: 10,
    category: 'LOGISTIQUE',
    categoryLabel: 'Logistique & Sécurité',
    question: 'Mes données personnelles et les justificatifs PDF des structures sont-ils protégés ?',
    answer:
      'Oui. Les mots de passe sont chiffrés avec BCrypt, l’authentification repose sur des jetons JWT signés avec révocation des sessions, et les justificatifs PDF officiels des écoles et associations sont strictement privés (accessibles uniquement au responsable de la structure et aux administrateurs). Seules les photos de présentation et informations publiques sont visibles par les visiteurs.',
  },
];

export const AboutFaqPage: React.FC = () => {
  const { user } = useAuth();
  const isBeneficiary = user?.role === 'BENEFICIARY';
  const [impact, setImpact] = useState<PublicImpactSummary | null>(null);
  const [category, setCategory] = useState<FaqCategory>('ALL');
  const [search, setSearch] = useState('');
  const [openIds, setOpenIds] = useState<number[]>([1]);

  useEffect(() => {
    analyticsApi.publicSummary().then(setImpact).catch(() => {});
  }, []);

  const filteredFaq = FAQ_ITEMS.filter((item) => {
    if (category !== 'ALL' && item.category !== category) return false;
    if (!search.trim()) return true;
    const needle = search.trim().toLowerCase();
    return (
      item.question.toLowerCase().includes(needle) ||
      item.answer.toLowerCase().includes(needle)
    );
  });

  const toggleItem = (id: number) => {
    setOpenIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const toggleAll = () => {
    if (openIds.length === filteredFaq.length) {
      setOpenIds([]);
    } else {
      setOpenIds(filteredFaq.map((f) => f.id));
    }
  };

  return (
    <div className="space-y-8">
      {/* Hero A propos */}
      <section className="overflow-hidden rounded-2xl bg-gradient-to-br from-emerald-800 via-emerald-700 to-teal-800 p-6 text-white shadow-md sm:p-10">
        <div className="grid items-center gap-8 lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-7">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-medium text-emerald-50">
              <Sparkles className="h-3.5 w-3.5" />
              À propos de MadrassaSolidarité
            </span>
            <h1 className="text-2xl font-extrabold tracking-tight sm:text-4xl">
              Une solidarité scolaire transparente, vérifiée et traçable de bout en bout
            </h1>
            <p className="text-sm leading-relaxed text-emerald-100 sm:text-base">
              <strong>MadrassaSolidarité</strong> connecte les donateurs citoyens et entreprises aux écoles publiques et
              associations éducatives partout au Maroc. Chaque établissement est contrôlé sur pièces officielles et
              chaque contribution — matérielle ou financière — est suivie jusqu’à sa réception effective.
            </p>
            <div className="flex flex-wrap gap-3 pt-1">
              {isBeneficiary ? (
                <Link
                  to="/beneficiary"
                  className="rounded-lg bg-white px-4 py-2 text-xs font-semibold text-emerald-800 shadow hover:bg-emerald-50"
                >
                  Accéder à mon espace structure
                </Link>
              ) : (
                <>
                  <Link
                    to="/"
                    className="rounded-lg bg-white px-4 py-2 text-xs font-semibold text-emerald-800 shadow hover:bg-emerald-50"
                  >
                    Découvrir les besoins scolaires
                  </Link>
                  <Link
                    to="/structures"
                    className="rounded-lg border border-white/30 bg-white/10 px-4 py-2 text-xs font-semibold text-white hover:bg-white/20"
                  >
                    Voir les écoles & associations
                  </Link>
                </>
              )}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 lg:col-span-5">
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Structures validées</p>
              <p className="mt-1 text-2xl font-bold">{impact?.validatedStructures ?? 0}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Besoins publiés</p>
              <p className="mt-1 text-2xl font-bold">{impact?.totalNeeds ?? 0}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Unités livrées</p>
              <p className="mt-1 text-2xl font-bold">{impact?.totalMaterialUnits ?? 0}</p>
            </div>
            <div className="rounded-xl bg-white/10 p-4 backdrop-blur-sm">
              <p className="text-xs text-emerald-100">Fonds collectés</p>
              <p className="mt-1 text-2xl font-bold">
                {Number(impact?.totalPaypalAmountMad ?? 0).toLocaleString('fr-FR')} MAD
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Comment ca marche (4 etapes) */}
      <section className="space-y-4">
        <div className="text-center">
          <h2 className="text-xl font-bold text-slate-900">Comment fonctionne MadrassaSolidarité ?</h2>
          <p className="mt-1 text-xs text-slate-500">
            Un parcours simple, encadré et transparent du dépôt du besoin jusqu’à la confirmation de réception.
          </p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {[
            {
              step: '01',
              icon: Building2,
              title: 'Vérification des écoles',
              desc: 'Les écoles et associations déposent leurs justificatifs PDF officiels et leur localisation avant validation par l’administration.',
            },
            {
              step: '02',
              icon: BookOpen,
              title: 'Publication des besoins',
              desc: 'Les structures validées publient leurs besoins illustrés (fournitures, livres, informatique) avec quantités et priorités.',
            },
            {
              step: '03',
              icon: HeartHandshake,
              title: 'Dons matériels ou PayPal',
              desc: 'Les donateurs proposent du matériel (avec photo) ou contribuent en ligne via PayPal avec reçu PDF vérifiable par QR code.',
            },
            {
              step: '04',
              icon: Truck,
              title: 'Collecte & Réception',
              desc: 'La logistique organise les collectes et affectations ; l’école confirme la réception, actualisant les compteurs en temps réel.',
            },
          ].map((item) => {
            const Icon = item.icon;
            return (
              <div key={item.step} className="card space-y-2.5">
                <div className="flex items-center justify-between">
                  <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-50 text-emerald-700">
                    <Icon className="h-5 w-5" />
                  </div>
                  <span className="text-xs font-extrabold text-emerald-600/60">ÉTAPE {item.step}</span>
                </div>
                <h3 className="text-sm font-bold text-slate-900">{item.title}</h3>
                <p className="text-xs leading-relaxed text-slate-600">{item.desc}</p>
              </div>
            );
          })}
        </div>
      </section>

      {/* 3 Engagements */}
      <section className="grid gap-4 md:grid-cols-3">
        <div className="card flex items-start gap-3">
          <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600" />
          <div className="space-y-1 text-xs">
            <p className="font-bold text-slate-900">100 % des structures contrôlées</p>
            <p className="text-slate-600">
              Aucune école ni association ne peut solliciter de dons sans vérification préalable de ses justificatifs PDF.
            </p>
          </div>
        </div>
        <div className="card flex items-start gap-3">
          <CreditCard className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600" />
          <div className="space-y-1 text-xs">
            <p className="font-bold text-slate-900">Paiements PayPal & Reçus QR</p>
            <p className="text-slate-600">
              Zéro donnée bancaire stockée sur la plateforme et reçu officiel PDF généré automatiquement avec QR code.
            </p>
          </div>
        </div>
        <div className="card flex items-start gap-3">
          <Lock className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600" />
          <div className="space-y-1 text-xs">
            <p className="font-bold text-slate-900">Traçabilité & Audit immuable</p>
            <p className="text-slate-600">
              Chaque étape clé (validation, don, livraison confirmée) est enregistrée dans un journal d’audit sécurisé.
            </p>
          </div>
        </div>
      </section>

      {/* FAQ : 10 questions les plus posees */}
      <section className="card space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-100 text-emerald-700">
              <HelpCircle className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900">Foire aux questions (FAQ)</h2>
              <p className="text-xs text-slate-500">Les 10 questions les plus fréquentes sur MadrassaSolidarité</p>
            </div>
          </div>

          <button
            type="button"
            onClick={toggleAll}
            className="text-xs font-semibold text-emerald-700 hover:underline"
          >
            {openIds.length === filteredFaq.length && filteredFaq.length > 0 ? 'Tout réduire' : 'Tout développer'}
          </button>
        </div>

        {/* Filtres FAQ */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap gap-1.5 text-xs">
            {(
              [
                ['ALL', 'Toutes (10)'],
                ['PLATEFORME', 'Plateforme'],
                ['DONATEURS', 'Donateurs & PayPal'],
                ['STRUCTURES', 'Écoles & Associations'],
                ['LOGISTIQUE', 'Logistique & Sécurité'],
              ] as Array<[FaqCategory, string]>
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setCategory(key)}
                className={`rounded-full px-3 py-1 font-medium transition ${
                  category === key
                    ? 'bg-emerald-600 text-white shadow-sm'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          <div className="relative w-full sm:w-64">
            <Search className="pointer-events-none absolute left-3 top-2 h-3.5 w-3.5 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Rechercher une question..."
              className="input-field !py-1.5 !pl-8 !text-xs"
            />
          </div>
        </div>

        {/* Liste accordeon */}
        {filteredFaq.length === 0 ? (
          <p className="rounded-xl border border-dashed border-slate-200 py-8 text-center text-xs text-slate-500">
            Aucune question ne correspond à votre recherche.
          </p>
        ) : (
          <div className="divide-y divide-slate-200 rounded-xl border border-slate-200">
            {filteredFaq.map((item) => {
              const isOpen = openIds.includes(item.id);
              return (
                <div key={item.id} className="bg-white first:rounded-t-xl last:rounded-b-xl">
                  <button
                    type="button"
                    onClick={() => toggleItem(item.id)}
                    className="flex w-full items-center justify-between gap-4 px-4 py-3.5 text-left hover:bg-slate-50/80"
                    aria-expanded={isOpen}
                  >
                    <div className="flex items-start gap-3">
                      <span className="mt-0.5 inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-emerald-100 text-[11px] font-bold text-emerald-800">
                        {item.id}
                      </span>
                      <div>
                        <span className="text-sm font-semibold text-slate-900">{item.question}</span>
                        <span className="ml-2 inline-block rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-medium text-slate-500">
                          {item.categoryLabel}
                        </span>
                      </div>
                    </div>
                    {isOpen ? (
                      <ChevronUp className="h-4 w-4 shrink-0 text-emerald-600" />
                    ) : (
                      <ChevronDown className="h-4 w-4 shrink-0 text-slate-400" />
                    )}
                  </button>
                  {isOpen && (
                    <div className="border-t border-slate-100 bg-slate-50/60 px-4 py-3.5 pl-12 text-xs leading-relaxed text-slate-700">
                      {item.answer}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* Appel a l'action */}
      <section className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-emerald-200 bg-emerald-50/80 p-6">
        <div className="space-y-1">
          <p className="inline-flex items-center gap-1.5 text-sm font-bold text-emerald-950">
            <CheckCircle2 className="h-4 w-4 text-emerald-600" />
            {user ? 'Merci de contribuer à la solidarité scolaire !' : 'Prêt à agir pour la réussite scolaire ?'}
          </p>
          <p className="text-xs text-emerald-800">
            {user
              ? 'Accédez directement à votre espace personnel pour suivre vos actions sur MadrassaSolidarité.'
              : 'Rejoignez MadrassaSolidarité en tant que donateur ou inscrivez votre école / association dès aujourd’hui.'}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {!isBeneficiary && (
            <Link to="/structures" className="btn-secondary !text-xs">
              Consulter les écoles
            </Link>
          )}
          {user ? (
            <Link to={homePathForRole(user.role)} className="btn-primary !text-xs">
              Accéder à mon espace
            </Link>
          ) : (
            <Link to="/register" className="btn-primary !text-xs">
              Créer un compte
            </Link>
          )}
        </div>
      </section>
    </div>
  );
};
