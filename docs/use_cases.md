# Cas d'Utilisation (Use Cases) — MadrassaSolidarité

Document de référence fonctionnel et UML destiné à l'implémentation de la plateforme **MadrassaSolidarité** (Architecture Microservices Spring Boot 3 / Java 17 / Apache Kafka / JWT / PayPal / React).

## Vue d'ensemble des acteurs

- **Acteurs principaux (5)** : `Visiteur`, `Donateur`, `Structure bénéficiaire`, `Responsable de collecte et distribution`, `Administrateur`.
- **Acteur secondaire (1)** : `PayPal` (Système externe — API REST Orders v2 & Webhooks).
- **Héritage UML (Généralisation)** : `Donateur`, `Structure bénéficiaire`, `Responsable de collecte et distribution` et `Administrateur` héritent des cas d'utilisation publics de `Visiteur`.
- **Cas d'utilisation transverse (`CU-00`)** : `S'authentifier (JWT)` — inclus (`<<include>>`) dans tous les cas d'utilisation protégés.

---

## 1. Acteur : Visiteur (non authentifié)

| ID | Cas d'utilisation | Module / Microservice | Description | Relations UML & Préconditions |
| :--- | :--- | :--- | :--- | :--- |
| **CU-01** | Consulter les besoins scolaires | M2 (`need-service`) | Visualiser la liste paginée des besoins validés et leur taux de couverture | Cas de base de `CU-02` |
| **CU-02** | Filtrer et rechercher les besoins | M2 (`need-service`) | Filtrer par catégorie, région/province/ville, statut, priorité et mode de don | `<<extend>>` de `CU-01` (pas de lien direct avec l'acteur) |
| **CU-03** | Consulter les statistiques publiques | M6 (`analytics-audit-service`) | Visualiser les chiffres clés publics d'impact | Indépendant |
| **CU-04** | S'inscrire sur la plateforme | M1 (`auth-user-service`) | Créer un compte Donateur ou soumettre une demande de Structure bénéficiaire | Cas de base de `CU-04b` |
| **CU-04b** | Soumettre des justificatifs | M1 (`auth-user-service`) | Joindre les informations/justificatifs d'établissement ou d'association (statut initial `PENDING`) | `<<extend>>` de `CU-04` (condition : profil Structure bénéficiaire) |

---

## 2. Acteur : Donateur (Particulier ou Entreprise)

| ID | Cas d'utilisation | Module / Microservice | Description | Relations UML & Préconditions |
| :--- | :--- | :--- | :--- | :--- |
| **CU-05** | Gérer son profil donateur | M1 (`auth-user-service`) | Consulter et modifier ses coordonnées et préférences | `<<include>>` `CU-00` |
| **CU-06** | Proposer un don matériel | M3 (`donation-service`) | Soumettre une offre matérielle (catégorie, description, état, quantité proposée, ville) | `<<include>>` `CU-00` ; cas de base de `CU-07` |
| **CU-07** | Associer le don à un besoin existant | M3 (`donation-service`) | Rattacher le don matériel à une demande ouverte précise (sinon don libre) | `<<extend>>` de `CU-06` (pas de lien direct avec l'acteur) |
| **CU-08** | Effectuer un don financier via PayPal | M4 (`donation-service`) | Choisir un montant (besoin ciblé ou fonds général) et initier le paiement PayPal Checkout | `<<include>>` `CU-00`, `CU-09`, `CU-10` ; acteur secondaire : `PayPal` |
| **CU-09** | Capturer et vérifier le paiement | M4 (`donation-service`) | Exécuter la capture serveur PayPal, vérifier la signature Webhook et garantir l'idempotence | Inclus (`<<include>>`) dans `CU-08` ; acteur secondaire : `PayPal` (pas de lien direct avec Donateur) |
| **CU-10** | Générer le reçu de don | M4 (`donation-service`) | Produire automatiquement un reçu PDF horodaté dès le statut `COMPLETED` | Inclus (`<<include>>`) dans `CU-08` |
| **CU-11** | Suivre l'historique de ses contributions | M6 (`analytics-audit-service`) | Consulter ses dons matériels (statuts logistiques) et ses dons financiers PayPal | `<<include>>` `CU-00` ; cas de base de `CU-12` |
| **CU-12** | Télécharger un reçu PDF | M4 (`donation-service`) | Télécharger le justificatif PDF d'un don financier complété | `<<extend>>` de `CU-11` (pas de lien direct avec l'acteur) |

---

## 3. Acteur : Structure bénéficiaire (Établissement scolaire ou Association)

| ID | Cas d'utilisation | Module / Microservice | Description | Relations UML & Préconditions |
| :--- | :--- | :--- | :--- | :--- |
| **CU-13** | Gérer le profil de la structure | M1 (`auth-user-service`) | Mettre à jour les informations de l'établissement/association et sa localisation | `<<include>>` `CU-00` |
| **CU-14** | Publier un besoin scolaire | M2 (`need-service`) | Publier une demande (catégorie, quantité, priorité, localisation, montant cible optionnel) | `<<include>>` `CU-00` ; **Précondition** : `{compte au statut Validé (APPROVED)}` |
| **CU-15** | Modifier ou annuler un besoin | M2 (`need-service`) | Modifier ou annuler un besoin existant | `<<include>>` `CU-00` ; **Précondition** : `{aucun don accepté ou payé lié}` |
| **CU-16** | Suivre les dons affectés | M5 (`logistics-service`) | Consulter les dons matériels et fonds PayPal attribués à ses besoins | `<<include>>` `CU-00` |
| **CU-17** | Confirmer la réception du matériel | M5 (`logistics-service`) | Valider les quantités reçues, la date et un commentaire (passe le don à `DISTRIBUTED` via Kafka) | `<<include>>` `CU-00` |
| **CU-18** | Consulter son tableau de bord | M6 (`analytics-audit-service`) | Visualiser l'état d'avancement de ses demandes (satisfaites, partielles, en attente) | `<<include>>` `CU-00` |

---

## 4. Acteur : Responsable de collecte et distribution

| ID | Cas d'utilisation | Module / Microservice | Description | Relations UML & Préconditions |
| :--- | :--- | :--- | :--- | :--- |
| **CU-19** | Examiner et valider un don matériel | M3 (`donation-service`) | Accepter (en fixant `acceptedQuantity <= proposedQuantity`) ou refuser une proposition | `<<include>>` `CU-00` |
| **CU-20** | Planifier une opération de collecte | M5 (`logistics-service`) | Créer une collecte (date, zone, dons regroupés) et passer les dons à `IN_COLLECTION` | `<<include>>` `CU-00` ; **Précondition** : `{don au statut Accepté (ACCEPTED)}` |
| **CU-21** | Affecter des dons aux bénéficiaires | M5 (`logistics-service`) | Attribuer des dons libres ou du matériel acquis via fonds PayPal à des besoins ouverts | `<<include>>` `CU-00` |
| **CU-22** | Suivre l'acheminement jusqu'à réception | M5 (`logistics-service`) | Suivre les distributions en cours et les confirmations de réception | `<<include>>` `CU-00` |
| **CU-23** | Consulter l'historique des opérations | M6 (`analytics-audit-service`) | Consulter le journal chronologique immuable des changements de statut | `<<include>>` `CU-00` |
| **CU-24** | Consulter le tableau de bord opérationnel | M6 (`analytics-audit-service`) | Suivre les collectes, dons à affecter et demandes en attente par région | `<<include>>` `CU-00` |

---

## 5. Acteur : Administrateur

| ID | Cas d'utilisation | Module / Microservice | Description | Relations UML & Préconditions |
| :--- | :--- | :--- | :--- | :--- |
| **CU-25** | Valider ou rejeter une structure bénéficiaire | M1 (`auth-user-service`) | Approuver (`APPROVED`) ou rejeter (`REJECTED` avec motif) une structure en attente | `<<include>>` `CU-00` |
| **CU-26** | Gérer les utilisateurs et rôles (RBAC) | M1 (`auth-user-service`) | Créer, activer/désactiver des comptes et gérer les rôles | `<<include>>` `CU-00` |
| **CU-27** | Gérer les catégories de matériel | M2 (`need-service`) | Créer, modifier ou désactiver les catégories (fournitures, livres, informatique) | `<<include>>` `CU-00` |
| **CU-28** | Superviser les transactions PayPal | M4 (`donation-service`) | Suivre les paiements (`INITIATED`, `COMPLETED`, `FAILED`, `REFUNDED`) et webhooks | `<<include>>` `CU-00` ; cas de base de `CU-29` ; acteur secondaire : `PayPal` |
| **CU-29** | Tracer l'affectation des fonds collectés | M4 (`donation-service`) | Rattacher les montants PayPal collectés aux lots de matériel achetés et distribués | `<<extend>>` de `CU-28` (pas de lien direct avec l'acteur) |
| **CU-30** | Consulter le tableau de bord global | M6 (`analytics-audit-service`) | Visualiser les indicateurs globaux par région, établissement, catégorie et canal PayPal | `<<include>>` `CU-00` ; cas de base de `CU-31` |
| **CU-31** | Exporter les rapports et audits | M6 (`analytics-audit-service`) | Exporter les statistiques et journaux d'audit en CSV/PDF | `<<extend>>` de `CU-30` (pas de lien direct avec l'acteur) |

---

## Correspondance Modules → Microservices

| Module fonctionnel | Microservice Spring Boot | Port | Base PostgreSQL |
| :--- | :--- | :--- | :--- |
| M1 — Utilisateurs, profils et accès | `auth-user-service` | 8081 | `db_auth` |
| M2 — Besoins scolaires | `need-service` | 8082 | `db_needs` |
| M3 — Dons matériels & M4 — Dons PayPal | `donation-service` | 8083 | `db_donations` |
| M5 — Collecte, affectation et distribution | `logistics-service` | 8084 | `db_logistics` |
| M6 — Tableaux de bord, statistiques et audit | `analytics-audit-service` | 8085 | `db_analytics` |
