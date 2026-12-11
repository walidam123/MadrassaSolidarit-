::::: titlepage

------------------------------------------------------------------------

\
**CAHIER DES CHARGES FONCTIONNEL**\
**Projet de Fin d'Année (PFA)**\

------------------------------------------------------------------------

::: {style="background-color: accentbg"}
**MadrassaSolidarité**\
Conception et développement d'une plateforme numérique collaborative de
gestion, de financement (PayPal) et de distribution des dons de matériel
scolaire
:::

::: tabularx
0.88L4.8cm Y **Réalisé par** & Walid Amahri\
& Anas Rami\
**Encadré par** & Dr Samiya Qanoune\
**Filière** & 5ème année Ingénierie Informatique et Réseaux (5IIR --
DDSI)\
**Version** & 1.0 -- Spécification fonctionnelle complète\
**Année universitaire** & 2026 -- 2027\
:::

Document de référence destiné à la validation fonctionnelle avant la
phase de conception technique et de développement.
:::::

# Liste des acronymes et abréviations {#liste-des-acronymes-et-abréviations .unnumbered}

::: longtable
L2.5cm \>

p-4

**Acronyme** & **Signification**\

**Acronyme** & **Signification (suite)**\

**5IIR** & 5ème année Ingénierie Informatique et Réseaux\
**ACID** & Atomicité, Cohérence, Isolation, Durabilité (*Atomicity,
Consistency, Isolation, Durability*) -- propriétés garantissant la
fiabilité des transactions en base de données\
**API** & Interface de Programmation d'Application (*Application
Programming Interface*)\
**C2C** & Consommateur à Consommateur (*Consumer-to-Consumer*) --
échanges directs entre particuliers\
**CDCF** & Cahier des Charges Fonctionnel\
**CMI** & Centre Monétique Interbancaire -- passerelle marocaine de
paiement électronique\
**CSRF** & *Cross-Site Request Forgery* -- faille de sécurité consistant
à faire exécuter une action non souhaitée par un utilisateur
authentifié\
**CSV** & *Comma-Separated Values* -- format de fichier texte tabulaire
séparé par des virgules\
**DDSI** & Développement Digital et Systèmes d'Information\
**EMSI** & École Marocaine des Sciences de l'Ingénieur\
**EUR** & Euro (devise monétaire européenne)\
**HTTPS** & *HyperText Transfer Protocol Secure* -- protocole de
communication web chiffré\
**MAD** & Dirham Marocain (*Moroccan Dirham*)\
**MoSCoW** & *Must have, Should have, Could have, Won't have* -- méthode
de priorisation des exigences\
**MVP** & Produit Minimum Viable (*Minimum Viable Product*) -- version
initiale fonctionnelle couvrant le cœur du besoin\
**OWASP** & *Open Worldwide Application Security Project* --
organisation et référentiel de sécurité applicative web\
**PDF** & *Portable Document Format* -- format standard de document
figé\
**PFA** & Projet de Fin d'Année\
**RBAC** & Contrôle d'Accès Basé sur les Rôles (*Role-Based Access
Control*)\
**RF** & Exigence Fonctionnelle (*Requis Fonctionnel*)\
**RG** & Règle de Gestion\
**RNF** & Exigence Non Fonctionnelle (*Requis Non Fonctionnel*)\
**RSE** & Responsabilité Sociétale des Entreprises\
**SGBD** & Système de Gestion de Base de Données\
**SQL** & *Structured Query Language* -- langage d'interrogation des
bases de données relationnelles\
**UML** & *Unified Modeling Language* -- langage standard de
modélisation logicielle\
**USD** & Dollar Américain (*United States Dollar*)\
**XSS** & *Cross-Site Scripting* -- faille permettant d'injecter du code
malveillant dans une page web\
:::

# Présentation générale du projet

## Contexte et problématique

L'accès au matériel scolaire (fournitures de base, manuels, livres et
équipements informatiques) demeure un défi majeur pour de nombreuses
familles et établissements scolaires, en particulier dans les zones
rurales et défavorisées du Maroc. Parallèlement, un fort élan de
solidarité existe chez les particuliers, les entreprises (démarches RSE)
et les associations souhaitant contribuer à la réussite scolaire.

Toutefois, l'absence d'un outil centralisé de coordination entre les
besoins réels exprimés sur le terrain et les dons disponibles complique
l'organisation des collectes, génère des doublons ou des déséquilibres
géographiques et limite la visibilité sur l'acheminement effectif des
ressources.

::: {style="background-color: accentbg"}
**Problématique centrale :**Comment concevoir une plateforme numérique
permettant de centraliser les besoins en matériel scolaire, de faciliter
la mise en relation entre donateurs (en nature ou via paiement en ligne
PayPal) et structures bénéficiaires, et d'assurer une traçabilité
rigoureuse des dons jusqu'à leur distribution et confirmation de
réception ?
:::

## Objectif général et objectifs spécifiques

L'objectif général est de concevoir et développer
**MadrassaSolidarité**, une plateforme web collaborative permettant aux
établissements scolaires et aux associations de publier leurs besoins,
aux donateurs de proposer du matériel ou d'effectuer un don financier
sécurisé via PayPal, et aux responsables de piloter l'ensemble de la
chaîne de collecte et de distribution.

Les objectifs spécifiques se déclinent comme suit :

- Centraliser et structurer les demandes de matériel scolaire par
  catégorie, quantité et localisation.

- Faciliter la mise en relation directe entre donateurs (particuliers,
  entreprises) et structures bénéficiaires vérifiées.

- Offrir un double canal de contribution : **dons matériels en nature**
  et **dons financiers en ligne via PayPal**.

- Mettre en place un système complet de suivi du cycle de vie des dons
  et des transactions financières.

- Garantir la traçabilité bout-en-bout des opérations de collecte,
  d'affectation, de distribution et de réception.

- Fournir des tableaux de bord et des indicateurs statistiques fiables
  pour le pilotage et la transparence.

- Assurer la sécurité des données, des paiements et le contrôle strict
  des accès selon les rôles.

## Périmètre du projet

Le périmètre fonctionnel de la version cible (MVP complet du PFA) inclut
les 5 modules obligatoires du cahier de proposition ainsi que le module
de dons financiers en ligne par PayPal :

1.  Gestion des utilisateurs, profils, rôles et validation des
    structures bénéficiaires.

2.  Gestion des besoins scolaires (publication, filtrage multicritères,
    suivi de couverture).

3.  Gestion des dons matériels (propositions, association aux besoins,
    quantités, statuts).

4.  Gestion des dons financiers en ligne via **PayPal Checkout**
    (paiement sécurisé, validation serveur, reçus et affectation).

5.  Organisation de la collecte, affectation des dons, confirmation de
    réception et historique.

6.  Tableaux de bord, visualisation statistique et historique des
    contributions.

**Hors périmètre initial (lot évolutif) :** le transport physique
(gestion de flotte), la comptabilité fiscale officielle
multi-juridictions et l'application mobile native relèvent d'évolutions
ultérieures détaillées à la section 9.

# Étude des solutions existantes et positionnement

Une analyse comparative des dispositifs existants au Maroc et à
l'international permet de situer précisément la valeur ajoutée de
**MadrassaSolidarité** :

- **Initiative Royale « Un Million de Cartables »**
  ([L'Opinion](https://lopinion.ma/fr/actu-maroc/operation-un-million-de-cartables--mobilisation-des-industries-locales_a21051?articleId=84df8524-23ab-48dc-9338-bfb368a7129d))
  : programme institutionnel majeur au Maroc piloté par les ministères
  concernés à la rentrée scolaire, mais non ouvert aux propositions
  directes et continues de dons citoyens ou d'entreprises.

- **Dir iddik** ([diriddik.ma](https://diriddik.ma/fr)) : plateforme
  marocaine de référence mettant en relation des bénévoles et des
  associations autour de projets sociaux et éducatifs, mais
  volontairement limitée au don de temps sans apport financier ni suivi
  logistique de matériel ([charte Dir
  iddik](https://diriddik.ma/fr/dir-iddik)).

- **DonorsChoose** ([donorschoose.org](https://www.donorschoose.org/)) :
  modèle américain dédié au financement participatif de besoins de
  classes par les enseignants, offrant une forte transparence mais
  limité aux États-Unis et exclusivement basé sur le financement
  monétaire.

- **Geev et Donnons.org** ([geev.com](https://www.geev.com/fr),
  [donnons.org](https://donnons.org/)) : plateformes géolocalisées de
  dons d'objets en nature entre particuliers, dépourvues de validation
  institutionnelle d'établissements scolaires, d'expression structurée
  de besoins en quantité et de gestion de collectes groupées.

- **Collectes associatives ponctuelles et réseaux sociaux**
  (ex. [HelloAsso](https://www.helloasso.com/associations/woman-care-44/collectes/rentree-scolaire-solidaire-maroc),
  [Caravanes
  Solidaires](https://caravanes-solidaires.org/kit-scolaire-maroc/),
  groupes Facebook/WhatsApp) : forte réactivité locale, mais dispersion
  de l'information, risques de doublons et traçabilité manuelle.

::: tabularx
L3.1cm Y Y Y Y **Critère** & **Dir iddik** & **DonorsChoose** & **Geev /
Donnons** & **MadrassaSolidarité**\
Canal de don & Bénévolat (temps) & Financier uniquement & Matériel (C2C)
& Matériel + PayPal\
Cible scolaire Maroc & Partielle (projets) & Non (États-Unis) & Non
(généraliste) & Oui (écoles & assoc.)\
Besoins structurés & Projets associatifs & Oui (par classe) & Non
(offres seules) & Oui (type, qté, lieu)\
Validation bénéficiaires & Associations & Écoles vérifiées & Aucune &
Validation admin\
Traçabilité logistique & Non applicable & Livraison fournisseur & Remise
simple & Collecte $\rightarrow$ réception\
:::

# Acteurs du système et contrôle d'accès (RBAC)

Le système distingue **cinq profils d'utilisateurs** aux responsabilités
cloisonnées :

1.  **Visiteur (non authentifié)** : découvre la plateforme, consulte
    les besoins scolaires validés, utilise les filtres de recherche et
    accède aux indicateurs publics d'impact.

2.  **Donateur (particulier ou entreprise)** : gère son profil, propose
    des dons matériels (liés à un besoin ou libres), effectue des dons
    financiers en ligne via PayPal, suit l'avancement de ses
    contributions et télécharge ses reçus.

3.  **Structure bénéficiaire (établissement scolaire ou association)** :
    soumet une demande d'inscription soumise à validation
    administrative, publie et met à jour ses besoins, suit les dons
    affectés et confirme la réception finale du matériel.

4.  **Responsable de collecte et distribution** : planifie les
    opérations de collecte, valide les quantités collectées, affecte les
    dons (matériels ou acquis via fonds PayPal) aux structures
    bénéficiaires et met à jour les statuts logistiques.

5.  **Administrateur** : valide ou rejette les comptes bénéficiaires,
    gère les utilisateurs, rôles et catégories de matériel, supervise
    les transactions PayPal (rapprochement, remboursements/litiges) et
    accède à l'intégralité des tableaux de bord et journaux d'audit.

::: tabularx
Y L1.6cm L1.8cm L2.0cm L2.1cm L1.8cm **Fonctionnalité / Module** &
**Visiteur** & **Donateur** & **Bénéficiaire** & **Resp. Collecte** &
**Admin**\
Consultation des besoins publics & L & L & L & L & L\
Publication / gestion de besoins & -- & -- & C, M (si validé) & L & L,
M, V\
Validation comptes bénéficiaires & -- & -- & -- & -- & V\
Proposition de don matériel & -- & C, L & L & L, V & L, V\
Don financier en ligne (PayPal) & -- & C, L & L (montant reçu) & L & L,
V\
Collecte & affectation des dons & -- & L (suivi) & L (suivi) & C, M, V &
C, M, V\
Confirmation de réception & -- & L & V (ses besoins) & L & V (secours)\
Tableaux de bord & statistiques & Public & Personnel & Personnel &
Opérationnel & Global\
Gestion catégories & utilisateurs & -- & Profil & Profil & Profil & C,
M, V\
:::

# Spécifications fonctionnelles détaillées

Les exigences ci-dessous sont priorisées selon la méthode **MoSCoW** :
**M** (*Must have* -- indispensable), **S** (*Should have* --
important), **C** (*Could have* -- souhaitable).

## Module 1 : Gestion des utilisateurs, profils et accès

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-01 & Inscription différenciée & Création de compte selon le rôle
(Donateur particulier/entreprise ou Structure bénéficiaire) avec champs
obligatoires et validation de format (email unique, mot de passe
robuste). & M\
RF-02 & Authentification sécurisée & Connexion par identifiants,
déconnexion, gestion de session sécurisée et procédure de
réinitialisation du mot de passe. & M\
RF-03 & Gestion de profil & Consultation et édition des informations
personnelles/institutionnelles, coordonnées et localisation. & M\
RF-04 & Validation des structures & Tout compte bénéficiaire démarre au
statut `En attente`. L'administrateur consulte les
informations/justificatifs et passe le compte à `Validé` ou `Rejeté`
(avec motif). & M\
RF-05 & Contrôle d'accès RBAC & Chaque route, API et vue est filtrée par
rôle ; toute tentative d'accès non autorisé est bloquée et journalisée.
& M\
:::

## Module 2 : Gestion des besoins scolaires

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-06 & Publication d'un besoin & Une structure validée crée une demande
incluant : titre, description, catégorie de matériel, quantité requise,
localisation (région, province, ville, établissement), niveau de
priorité et, si le financement PayPal est activé, un **montant cible
estimé**. & M\
RF-07 & Consultation et filtrage & Moteur de recherche et filtres
combinables par catégorie, région/localisation, statut, priorité et mode
de don accepté (matériel, financier ou mixte). & M\
RF-08 & Suivi de couverture & Affichage en temps réel des quantités
couvertes/restantes et, le cas échéant, de la jauge financière collectée
via PayPal. & M\
RF-09 & Gestion du statut & Transitions gérées : `Ouvert` $\rightarrow$
`Partiellement couvert` $\rightarrow$ `Satisfait` $\rightarrow$
`Clôturé` (ou `Annulé`). & M\
RF-10 & Édition contrôlée & Modification ou annulation autorisée
uniquement tant qu'aucun don matériel n'est accepté ni aucun don PayPal
complété n'est lié. & S\
:::

## Module 3 : Gestion des dons matériels

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-11 & Proposition de don & Un donateur soumet un don en précisant la
catégorie, la description, l'état du matériel (neuf / bon état), la
quantité proposée et la ville de mise à disposition. & M\
RF-12 & Liaison à un besoin & Le don peut être associé à une demande
existante ou publié comme **don libre** à affecter par le responsable. &
M\
RF-13 & Quantités proposées vs. acceptées & Distinction entre quantité
proposée par le donateur et quantité acceptée par le responsable, avec
mise à jour automatique du reste à couvrir. & M\
RF-14 & Cycle de vie du don & Suivi strict des états : `Proposé`
$\rightarrow$ `Accepté` (ou `Refusé`) $\rightarrow$
`En cours de collecte` $\rightarrow$ `Distribué`. & M\
RF-15 & Suivi côté donateur & Tableau récapitulatif permettant au
donateur de suivre en temps réel l'état logistique de chacun de ses dons
matériels. & M\
:::

## Module 4 : Gestion des dons financiers en ligne via PayPal

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-16 & Choix de la cible du don & Le donateur choisit soit de financer
un **besoin scolaire précis** (contribution totale ou partielle), soit
d'effectuer un **don libre** au fonds solidaire général. & M\
RF-17 & Saisie du montant et devise & Montants prédéfinis ou saisie
libre (avec montant minimum configurable). Affichage clair de la devise
traitée par PayPal (EUR/USD en environnement Sandbox ou production) et
de son équivalent indicatif en MAD. & M\
RF-18 & Paiement sécurisé PayPal Checkout & Création de commande côté
serveur, redirection ou affichage des boutons officiels **PayPal
Checkout**, puis capture et vérification côté serveur (API Orders /
Webhooks) avant validation. & M\
RF-19 & Suivi des états transactionnels & Enregistrement de
l'identifiant de transaction PayPal, de l'horodatage, du montant et du
statut : `Initié` $\rightarrow$ `En attente` $\rightarrow$ `Complété`
(ou `Échoué` / `Annulé` / `Remboursé`). & M\
RF-20 & Mise à jour et reçu de don & Dès validation serveur
(`Complété`), incrémentation automatique du montant collecté sur le
besoin et génération d'un **reçu récapitulatif** (référence, date,
montant, projet/bénéficiaire) téléchargeable par le donateur. & M\
RF-21 & Traçabilité d'utilisation des fonds & L'administrateur ou le
responsable peut lier les fonds collectés à un lot de matériel acheté et
affecté, garantissant une transparence complète jusqu'à la réception par
l'école. & S\
:::

## Module 5 : Collecte, affectation et distribution

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-22 & Planification des collectes & Création d'opérations de collecte
(date, zone/point de collecte, responsable, dons regroupés) et passage
des dons liés à `En cours de collecte`. & M\
RF-23 & Affectation aux bénéficiaires & Attribution des dons libres ou
des lots acquis via dons PayPal aux structures bénéficiaires selon leurs
besoins ouverts. & M\
RF-24 & Confirmation de réception & La structure bénéficiaire confirme
la réception effective (date, quantités réellement reçues, remarque ou
justificatif optionnel), clôturant la livraison (`Distribué`). & M\
RF-25 & Historique d'audit & Conservation chronologique et non
modifiable de chaque changement de statut (acteur, date/heure,
ancien/nouveau statut, commentaire). & M\
:::

## Module 6 : Tableaux de bord, statistiques et reporting

::: tabularx
L1.4cm L3.4cm Y L1.1cm **ID** & **Exigence** & **Description et critères
d'acceptation** & **Prio.**\
RF-26 & Suivi global des demandes & Compteurs et taux de demandes
`Satisfaites`, `Partiellement couvertes` et `En attente`. & M\
RF-27 & Visualisation par catégorie et canal & Graphiques répartissant
les dons matériels par catégorie ainsi que l'évolution des **montants
financiers collectés via PayPal**. & M\
RF-28 & Statistiques géographiques & Agrégations par région, province et
établissement scolaire pour identifier les zones prioritaires. & M\
RF-29 & Historique des contributions & Vue consolidée par donateur (dons
matériels + dons PayPal + reçus) et par structure bénéficiaire. & M\
RF-30 & Export de synthèse & Export des statistiques ou de l'historique
des opérations au format CSV/PDF pour les rapports associatifs ou
administratifs. & C\
:::

# Flux métier et cycles de vie

## Cycle de vie d'un don matériel

La figure [1](#fig:don-materiel){reference-type="ref"
reference="fig:don-materiel"} illustre les transitions autorisées d'un
don matériel, depuis sa soumission par le donateur jusqu'à la
confirmation de réception par la structure bénéficiaire.

<figure id="fig:don-materiel" data-latex-placement="H">

<figcaption>Machine à états du cycle de vie d’un don
matériel</figcaption>
</figure>

## Workflow d'un don financier via PayPal

La figure [2](#fig:don-paypal){reference-type="ref"
reference="fig:don-paypal"} décrit la chaîne sécurisée d'un paiement en
ligne via PayPal, mettant en évidence la validation obligatoire côté
serveur avant toute mise à jour de la couverture du besoin.

<figure id="fig:don-paypal" data-latex-placement="H">

<figcaption>Cycle de vie d’une transaction de don financier via
PayPal</figcaption>
</figure>

# Règles de gestion métier

::: tabularx
L1.4cm Y **Code** & **Règle de gestion**\
RG-01 & Une structure bénéficiaire ne peut publier aucun besoin tant que
son compte n'est pas au statut `Validé` par un administrateur.\
RG-02 & Pour un don matériel, la quantité acceptée ne peut jamais
excéder la quantité proposée par le donateur.\
RG-03 & Lorsqu'un besoin atteint 100 % de sa quantité requise (ou de son
montant cible), son statut bascule automatiquement à `Satisfait`.\
RG-04 & Un don financier n'est jamais marqué `Complété` sur la seule
redirection du navigateur ; une confirmation serveur via l'API PayPal
Orders ou un webhook signé est obligatoire.\
RG-05 & Le traitement des callbacks/webhooks PayPal doit être
**idempotent** : un même identifiant de transaction PayPal ne peut
jamais être crédité deux fois.\
RG-06 & Si un don financier dépasse le montant restant d'un besoin
ciblé, le système bloque l'excédent ou affecte explicitement le surplus
au fonds solidaire général (avec accord du donateur).\
RG-07 & Toute transition de statut (besoin, don matériel, don financier
ou collecte) doit respecter le graphe autorisé et enregistrer une trace
horodatée immuable.\
RG-08 & La confirmation de réception est réservée à la structure
bénéficiaire destinataire (ou à l'administrateur en cas d'assistance
tracée).\
:::

# Exigences non fonctionnelles

- **RNF-01 -- Sécurité et conformité des paiements :** aucune donnée de
  carte bancaire ou identifiant PayPal sensible n'est stocké sur les
  serveurs de MadrassaSolidarité (délégation complète à PayPal). Les
  échanges transitent en HTTPS, les mots de passe sont hachés
  (ex. bcrypt/Argon2), le contrôle RBAC est appliqué côté serveur et les
  protections contre les failles OWASP (XSS, CSRF, injections SQL) sont
  actives.

- **RNF-02 -- Cohérence et intégrité transactionnelle :** les opérations
  critiques (validation de don, capture PayPal, mise à jour de quantité
  restante, confirmation de réception) s'exécutent dans des transactions
  atomiques (ACID).

- **RNF-03 -- Traçabilité et auditabilité :** conservation de
  l'historique complet des statuts, des confirmations de réception et
  des références de transactions PayPal.

- **RNF-04 -- Ergonomie et accessibilité :** interface claire, adaptée
  aux profils non techniques (enseignants/directeurs en zone rurale,
  donateurs grand public), 100 % responsive (ordinateur, tablette,
  smartphone), permettant d'effectuer un don en 3 étapes maximum.

- **RNF-05 -- Performance :** pagination côté serveur sur les listes de
  besoins et de dons, temps de réponse rapide sur les filtres et
  tableaux de bord statistiques.

- **RNF-06 -- Maintenabilité et évolutivité :** architecture modulaire
  et code documenté facilitant l'intégration ultérieure d'autres
  passerelles de paiement (ex. CMI) et des modules facultatifs.

# Données et entités métier principales

Sans préjuger du choix final du SGBD (traité dans le Cahier des Charges
Technique), la base de données devra gérer les entités suivantes
(conformément à la section 6 de la proposition de sujet, enrichie pour
le paiement PayPal) :

- **Utilisateur & Rôle** : identité, identifiants sécurisés, rôle,
  statut du compte.

- **StructureBénéficiaire** : type (établissement scolaire /
  association), localisation (région, province, ville), responsable,
  statut de validation administrative.

- **CatégorieMatériel** : nomenclature des fournitures, livres, matériel
  informatique et équipements.

- **Besoin** : structure demanderesse, catégorie, quantité demandée,
  quantité couverte, montant cible (optionnel), montant collecté,
  priorité, statut.

- **DonMatériel** : donateur, besoin associé (facultatif), catégorie,
  état, quantité proposée, quantité acceptée, statut.

- **DonFinancier (TransactionPayPal)** : donateur, besoin associé
  (facultatif), montant, devise, référence PayPal (`order_id` /
  `capture_id`), statut, date, référence de reçu.

- **OpérationCollecte & Distribution** : date, lieu, responsable, dons
  affectés, structure destinataire.

- **ConfirmationRéception** : distribution concernée, quantités reçues,
  date, commentaire, validateur.

- **HistoriqueStatut** : entité ciblée, ancien statut, nouveau statut,
  acteur, horodatage.

# Fonctionnalités évolutives et livrables attendus

## Extensions facultatives (selon l'avancement)

Conformément à la feuille de route du PFA, les modules suivants pourront
être intégrés en lot complémentaire après validation du cœur fonctionnel
:

- Cartographie interactive des besoins par région et province du Maroc.

- Système de recommandation de dons selon les besoins urgents et la
  proximité géographique.

- Notifications automatiques (email / in-app) lors des validations,
  collectes, réceptions et paiements PayPal.

- Génération avancée de rapports d'impact PDF.

- Optimisation semi-automatique de l'affectation des dons selon les
  quantités et priorités.

- Application mobile complémentaire.

## Livrables et critères de réception finale

À l'issue du projet, l'équipe remettra les **9 livrables** prévus :
cahier des charges (fonctionnel et technique), diagrammes UML et modèle
de données, maquettes d'interfaces, code source documenté, plateforme
fonctionnelle déployée (incluant PayPal en mode Sandbox), base de
données de démonstration, documentation technique et guide utilisateur,
rapport de tests, ainsi que le rapport final et la présentation de
démonstration.

La plateforme sera considérée conforme dès lors qu'une structure
bénéficiaire validée peut publier un besoin, qu'un donateur peut
proposer un don matériel ou effectuer un paiement PayPal tracé avec
reçu, et qu'un responsable peut piloter la distribution jusqu'à la
confirmation de réception en garantissant la cohérence des données et la
simplicité d'utilisation.
