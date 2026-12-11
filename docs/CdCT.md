::::: titlepage

------------------------------------------------------------------------

\
**CAHIER DES CHARGES TECHNIQUE**\
**Architecture Microservices, Kafka, JWT, React & PayPal**\

------------------------------------------------------------------------

::: {style="background-color: accentbg"}
**MadrassaSolidarité**\
Spécifications d'architecture logicielle, choix technologiques
justifiés, sécurité, intégration de paiement en ligne et stratégie de
déploiement
:::

::: tabularx
0.88L4.8cm Y **Réalisé par** & Walid Amahri\
& Anas Rami\
**Encadré par** & Dr Samiya Qanoune\
**Filière** & 5ème année Ingénierie Informatique et Réseaux (5IIR --
DDSI)\
**Version** & 1.0 -- Spécification technique pour validation\
**Année universitaire** & 2026 -- 2027\
:::

Document destiné à la validation de l'architecture technique par
l'encadrante avant le démarrage du développement.
:::::

# Liste des acronymes et abréviations {#liste-des-acronymes-et-abréviations .unnumbered}

Le tableau ci-dessous recense et explique l'ensemble des acronymes
techniques utilisés dans le présent Cahier des Charges Technique.

::: longtable
L2.8cm L13.0cm **Acronyme** & **Signification et rôle dans le projet**\
**Acronyme** & **Signification et rôle dans le projet**\
**ACID** & *Atomicity, Consistency, Isolation, Durability* -- Propriétés
garantissant la fiabilité des transactions en base de données.\
**API** & *Application Programming Interface* -- Interface permettant la
communication structurée entre composants logiciels (Front-End,
microservices, PayPal).\
**CdCF / CdCT** & Cahier des Charges Fonctionnel / Cahier des Charges
Technique.\
**CI/CD** & *Continuous Integration / Continuous Deployment* --
Automatisation de la compilation, des tests et du déploiement.\
**CORS** & *Cross-Origin Resource Sharing* -- Mécanisme de sécurité HTTP
contrôlant les domaines autorisés à appeler l'API.\
**CRUD** & *Create, Read, Update, Delete* -- Les quatre opérations de
base sur les données persistantes.\
**CSRF** & *Cross-Site Request Forgery* -- Attaque visant à faire
exécuter une requête non souhaitée par un utilisateur authentifié.\
**DDD** & *Domain-Driven Design* -- Approche de conception guidée par le
métier utilisée pour découper les microservices.\
**DLT** & *Dead Letter Topic* -- Topic Kafka dédié aux messages en échec
après plusieurs tentatives de traitement.\
**DTO** & *Data Transfer Object* -- Objet dédié au transfert sécurisé de
données entre couches ou services sans exposer les entités internes.\
**EDA** & *Event-Driven Architecture* -- Architecture pilotée par les
événements (mise en œuvre via Apache Kafka).\
**EMSI** & École Marocaine des Sciences de l'Ingénieur.\
**HMAC** & *Hash-based Message Authentication Code* -- Algorithme
cryptographique de signature utilisé pour les jetons JWT (ex. HS256).\
**HTTP / HTTPS** & *HyperText Transfer Protocol (Secure)* -- Protocole
de communication web ; la version HTTPS chiffre les échanges via TLS.\
**JDK** & *Java Development Kit* -- Kit de développement Java utilisé
ici en version 17 (LTS) pour compiler et exécuter les microservices
Spring Boot.\
**JPA** & *Jakarta Persistence API* -- Spécification Java standard de
persistance relationnelle utilisée par Spring Data JPA.\
**JSON** & *JavaScript Object Notation* -- Format léger d'échange de
données utilisé par les API REST et les messages Kafka.\
**JVM** & *Java Virtual Machine* -- Machine virtuelle exécutant les
microservices Java / Spring Boot.\
**JWT** & *JSON Web Token* -- Jeton signé et autonome (*stateless*)
transportant l'identité et le rôle de l'utilisateur authentifié.\
**KRaft** & *Kafka Raft* -- Mode de fonctionnement moderne d'Apache
Kafka sans dépendance à Apache ZooKeeper.\
**LTS** & *Long-Term Support* -- Version bénéficiant d'un support de
maintenance et de sécurité prolongé (ici Java 17 LTS).\
**MAD** & Dirham marocain (*Moroccan Dirham*).\
**MSA** & *Microservices Architecture* -- Architecture logicielle
composée de services indépendants, déployables séparément.\
**ORM** & *Object-Relational Mapping* -- Correspondance automatique
entre objets Java et tables relationnelles (ex. Hibernate).\
**OWASP** & *Open Worldwide Application Security Project* -- Référentiel
international des bonnes pratiques de sécurité applicative.\
**PFA** & Projet de Fin d'Année.\
**RBAC** & *Role-Based Access Control* -- Contrôle d'accès fondé sur les
rôles (Donateur, Bénéficiaire, Responsable, Administrateur).\
**REST** & *Representational State Transfer* -- Style d'architecture
d'API web basé sur les ressources et les méthodes HTTP.\
**RSA** & Algorithme de cryptographie asymétrique (clé privée / clé
publique) utilisable pour signer les JWT (RS256).\
**SDK** & *Software Development Kit* -- Kit de développement fourni par
un service tiers (ex. SDK React PayPal).\
**SGBD** & Système de Gestion de Base de Données (ici PostgreSQL).\
**SPA** & *Single Page Application* -- Application web monopage
dynamique développée ici avec React.\
**SQL / SQLi** & *Structured Query Language* / *SQL Injection* (faille
d'injection de code SQL).\
**TLS** & *Transport Layer Security* -- Protocole cryptographique
sécurisant les communications réseau (HTTPS).\
**UUID** & *Universally Unique Identifier* -- Identifiant unique
universel sur 128 bits utilisé pour identifier les ressources entre
microservices.\
**VPS** & *Virtual Private Server* -- Serveur privé virtuel utilisé pour
héberger les conteneurs Docker du prototype.\
**XSS** & *Cross-Site Scripting* -- Faille permettant l'injection de
scripts malveillants dans une page web.\
**YAML** & *YAML Ain't Markup Language* -- Format lisible utilisé pour
les fichiers de configuration Spring Boot et Docker Compose.\
:::

# Objectif du document et critères de justification

Le présent Cahier des Charges Technique (CdCT) définit l'architecture
logicielle, les choix technologiques, les protocoles de communication,
les mécanismes de sécurité et l'environnement de déploiement de la
plateforme **MadrassaSolidarité**. Il traduit les exigences du Cahier
des Charges Fonctionnel (CdCF) en spécifications d'ingénierie prêtes
pour la phase de conception détaillée (UML) et de développement.

Conformément aux exigences de la proposition de sujet (section 5),
chaque décision technique est systématiquement justifiée selon quatre
axes directeurs :

- **Performance** : faible latence des requêtes de consultation,
  traitement asynchrone non bloquant des événements métier et pagination
  côté serveur.

- **Sécurité** : authentification *stateless* par JWT, contrôle d'accès
  RBAC multi-niveaux, délégation complète des données bancaires à PayPal
  et durcissement OWASP.

- **Maintenabilité** : découpage modulaire en microservices alignés sur
  les domaines métier (DDD), contrat d'API documenté (OpenAPI) et tests
  automatisés.

- **Évolutivité** : capacité à faire monter en charge indépendamment un
  service critique (ex. dons ou statistiques) et à ajouter des modules
  futurs (application mobile, cartographie, notifications) sans refonte
  du cœur.

# Architecture logicielle globale (MSA)

## Vue d'ensemble

**MadrassaSolidarité** adopte une **architecture microservices (MSA)**
adossée à une **architecture orientée événements (EDA)** et une
interface web **SPA (React)**. Le système est structuré autour de **cinq
microservices métier** indépendants, orchestrés par les briques
d'infrastructure **Spring Cloud** (API Gateway, Service Discovery et
Config Server) et découplés par un bus d'événements **Apache Kafka**.

<figure id="fig:arch-globale" data-latex-placement="!htbp">

<figcaption>Architecture logicielle globale de MadrassaSolidarité
(Spring Boot MSA, Kafka, React et PayPal)</figcaption>
</figure>

## Découpage des microservices et responsabilités

Chaque microservice est autonome, possède sa propre base de données
logique/physique (*Database-per-Service*) et expose une API REST
documentée. Le
tableau [\[tab:microservices\]](#tab:microservices){reference-type="ref"
reference="tab:microservices"} synthétise le rôle de chaque composant.

::: tabularx
L3.2cm L1.2cm L2.2cm Y **Service** & **Port** & **Base dédiée** &
**Responsabilités principales**\
`config-server` & 8888 & -- & Centralisation externalisée des
configurations YAML par profil (`dev`, `docker`, `prod`) via Spring
Cloud Config.\
`discovery-server` & 8761 & -- & Registre dynamique des instances
(Netflix Eureka).\
`api-gateway` & 8080 & -- & Routage centralisé, vérification JWT, CORS,
*rate limiting*.\
`auth-user-service` & 8081 & `db_auth` & Inscription, login,
émission/renouvellement JWT, profils, validation des structures
bénéficiaires par l'admin.\
`need-service` & 8082 & `db_needs` & Publication/filtrage des besoins,
catégories de matériel, suivi des quantités et montants couverts.\
`donation-service` & 8083 & `db_donations` & Dons matériels, intégration
PayPal Orders v2 & Webhooks, génération des reçus PDF.\
`logistics-service` & 8084 & `db_logistics` & Planification des
collectes, affectation des dons aux bénéficiaires, confirmation de
réception.\
`analytics-audit-service` & 8085 & `db_analytics` & Agrégation des
statistiques, tableaux de bord, journal d'audit immuable et
notifications email.\
:::

## Gestion centralisée des configurations (Spring Cloud Config Server)

Afin d'éviter la duplication des fichiers `application.yml` sur cinq
microservices et de faciliter le passage d'un environnement à un autre
(`dev`, `docker`, `prod`), **Spring Cloud Config Server** centralise
l'ensemble des paramètres dans un dépôt Git dédié (`config-repo`) :

- **Séparation des profils :** chaque microservice charge au démarrage
  sa configuration propre (ex. `donation-service-docker.yml`) ainsi que
  les propriétés partagées (`application.yml` : adresses Kafka, Eureka,
  journaux).

- **Rechargement à chaud :** les paramètres métier non structurels
  (ex. montant minimum de don, seuils de pagination) peuvent être
  actualisés sans redémarrage grâce à `@RefreshScope` et Spring Boot
  Actuator.

- **Protection des secrets :** les clés sensibles
  (`PAYPAL_CLIENT_SECRET`, clé de signature JWT, mots de passe
  PostgreSQL) ne sont jamais stockées en clair dans Git ; elles sont
  injectées par variables d'environnement ou chiffrées côté Config
  Server.

# Stratégie de communication inter-services

L'architecture combine de manière raisonnée les communications
**synchrones** et **asynchrones** afin de concilier cohérence immédiate
et forte résilience.

## Communication synchrone (OpenFeign / REST interne)

La communication synchrone via **Spring Cloud OpenFeign** est
strictement réservée aux **vérifications bloquantes** nécessaires avant
d'accepter une commande utilisateur :

- Avant d'enregistrer un don matériel ou d'initier une commande PayPal
  ciblée, `donation-service` appelle `need-service` pour vérifier que le
  besoin existe, qu'il est `Ouvert` ou `Partiellement couvert` et pour
  connaître le reste à couvrir.

- Des délais d'expiration (*timeouts*) courts et un coupe-circuit
  (**Resilience4j Circuit Breaker**) protègent la plateforme contre
  toute défaillance en cascade.

## Communication asynchrone (Apache Kafka -- EDA)

Toutes les propagations d'état, mises à jour de compteurs, générations
d'audit et notifications transitent de manière **asynchrone** via
**Apache Kafka** (déployé en mode **KRaft**, sans ZooKeeper). Si un
service consommateur redémarre, les événements sont conservés dans le
broker et traités sans perte dès son retour. Les messages non traitables
après 3 tentatives sont redirigés vers un *Dead Letter Topic* (DLT).

::: tabularx
L4.2cm L2.1cm L3.0cm Y **Topic Kafka** & **Producteur** &
**Consommateur(s)** & **Effet métier déclenché**\
`structure.validated` & `auth-user` & `analytics-audit` & Journalisation
d'audit et notification email à la structure.\
`donation.paypal.completed` & `donation` & `need`, `analytics-audit` &
Incrémentation du montant collecté, passage éventuel à `Satisfait`, mise
à jour des stats et envoi du reçu.\
`donation.material.updated` & `donation` & `need`, `analytics-audit` &
Mise à jour de la quantité couverte et entrée dans l'historique des
statuts.\
`logistics.delivery.confirmed` & `logistics` & `donation`, `need`,
`analytics-audit` & Passage du don à `Distribué`, actualisation du
besoin et trace finale de réception.\
:::

# Choix de la stack technologique et justifications

Le tableau [\[tab:stack\]](#tab:stack){reference-type="ref"
reference="tab:stack"} présente l'ensemble des technologies retenues
ainsi que leur justification au regard des quatre critères imposés par
le sujet.

::: tabularx
L2.5cm L3.3cm Y **Couche** & **Technologie** & **Justification
(Performance, Sécurité, Maintenabilité, Évolutivité)**\
Back-End & Java 17 (JDK 17 LTS), Spring Boot 3, Spring Cloud &
Écosystème mature, typage fort, productivité élevée, support natif MSA
(Config Server, Gateway, Eureka, OpenFeign) et sécurité industrielle.\
Messaging & Apache Kafka (KRaft) + Spring Kafka & Haut débit,
persistance des messages, découplage fort entre microservices et
résilience aux pannes.\
Sécurité & Spring Security 6 + JWT (HS256/RS256) & Authentification
*stateless* parfaitement adaptée aux microservices sans session partagée
; contrôle RBAC déclaratif.\
Persistance & PostgreSQL 16 + Spring Data JPA & SGBD relationnel
robuste, transactions ACID strictes (essentielles pour les dons et
quantités), indexation performante.\
Paiement & PayPal REST API (Orders v2) & Passerelle internationale
reconnue, mode Sandbox gratuit pour le PFA, API serveur sécurisée et
webhooks signés.\
Front-End & React 18, Vite, TypeScript, Tailwind CSS & SPA réactive,
typage TypeScript réduisant les bugs, composants réutilisables,
interface responsive rapide.\
Visualisation & Recharts + OpenPDF / iText & Graphiques interactifs
légers côté React ; génération propre de reçus PDF côté serveur.\
DevOps & Docs & Docker Compose, Swagger/OpenAPI 3, GitHub Actions &
Environnement reproductible en une commande, documentation d'API
interactive et intégration continue automatisée.\
:::

# Architecture technique de l'intégration PayPal

L'intégration de PayPal dans `donation-service` repose sur l'**API
PayPal Orders v2** combinée au composant officiel
`@paypal/react-paypal-js` côté Front-End. Aucun numéro de carte bancaire
ne transite par les serveurs de MadrassaSolidarité.

<figure id="fig:paypal-flow" data-latex-placement="!htbp">

<figcaption>Chaîne technique sécurisée d’un paiement de don via PayPal
Checkout</figcaption>
</figure>

## Mécanismes de fiabilité et sécurité du paiement

- **Validation strictement côté serveur :** le montant, la devise et la
  validité du besoin sont contrôlés par `donation-service` avant l'appel
  à PayPal. La capture (`POST /v2/checkout/orders/{id}/capture`) est
  exécutée exclusivement côté serveur.

- **Webhooks signés et idempotence :** l'endpoint
  `POST /api/donations/paypal/webhook` vérifie la signature
  cryptographique PayPal (`PAYMENT.CAPTURE.COMPLETED`,
  `PAYMENT.CAPTURE.REFUNDED`). Une contrainte d'unicité SQL sur
  `paypal_order_id` garantit qu'un paiement ne peut jamais être crédité
  deux fois.

- **Gestion des environnements et devises :** les identifiants
  (`PAYPAL_CLIENT_ID`, `PAYPAL_CLIENT_SECRET`,
  `PAYPAL_MODE=sandbox|live`) sont injectés via variables
  d'environnement. Les paiements sont traités dans une devise supportée
  par PayPal (EUR ou USD) avec affichage de la conversion indicative en
  MAD côté interface.

# Architecture de sécurité et contrôle d'accès (JWT)

::: {style="background-color: accentbg"}
**Principe directeur :**L'authentification est entièrement *stateless*
via JWT : aucun état de session n'est répliqué entre les microservices,
garantissant une scalabilité horizontale directe.
:::

## Cycle d'authentification et jetons JWT

1.  L'utilisateur s'authentifie sur `POST /api/auth/login`
    (`auth-user-service`). Le mot de passe est vérifié par **BCrypt**
    (facteur de coût $\ge 10$).

2.  En cas de succès, le service délivre un **Access Token JWT** de
    courte durée (15 minutes) et un **Refresh Token** (7 jours, stocké
    de manière sécurisée et révocable en base).

3.  Le *payload* du JWT embarque les *claims* essentiels : `sub` (UUID
    utilisateur), `role` (`DONOR`, `BENEFICIARY`, `LOGISTICS`, `ADMIN`),
    `structureStatus` (`PENDING`, `APPROVED`, `REJECTED`) et `exp`.

4.  À chaque requête, **Spring Cloud Gateway** valide la signature et
    l'expiration du JWT, rejette les requêtes invalides
    (`401 Unauthorized`) et propage le jeton vers le microservice cible.

5.  Chaque microservice applique un contrôle **RBAC** fin via
    `@PreAuthorize` (ex. interdire à une structure de publier un besoin
    si `structureStatus != APPROVED`).

## Durcissement OWASP

- **Chiffrement et transport :** protocole HTTPS (TLS 1.2/1.3)
  obligatoire en déploiement.

- **Validation des entrées :** utilisation systématique de DTO validés
  (`jakarta.validation`) et de requêtes paramétrées JPA pour neutraliser
  les injections SQL (SQLi).

- **Protection Web :** politique CORS restreinte à l'origine du
  Front-End React, échappement natif du DOM par React (anti-XSS) et
  gestion des secrets hors du code source (jamais committés dans Git).

# Persistance des données et conception des API REST

## Stratégie de base de données (*Database-per-Service*)

Afin de préserver l'indépendance des microservices, chaque service
accède exclusivement à sa propre base PostgreSQL :

- `db_auth` : tables `users`, `beneficiary_structures`,
  `refresh_tokens`.

- `db_needs` : tables `categories`, `needs` (avec index sur `region`,
  `category_id`, `status`).

- `db_donations` : tables `material_donations`, `paypal_donations`
  (index unique sur `paypal_order_id`), `receipts`.

- `db_logistics` : tables `collection_operations`, `distributions`,
  `reception_confirmations`.

- `db_analytics` : tables `status_audit_logs`,
  `daily_metrics_snapshots`.

Les références entre microservices (ex. `need_id` dans
`donation-service`) sont stockées sous forme d'**UUID** sans jointure
SQL inter-bases.

## Contrat des principaux endpoints API REST

Toutes les API exposées via `api-gateway` respectent les conventions
REST, retournent du JSON, supportent la pagination
(`?page=0&size=20&sort=...`) et utilisent le format standard
`ProblemDetail` (RFC 7807) de Spring Boot 3 pour les erreurs.

::: tabularx
L1.2cm L5.4cm L2.5cm Y **Méth.** & **Endpoint** & **Rôle requis** &
**Action réalisée**\
POST & `/api/auth/register`, `/login` & Public & Inscription et
obtention des jetons JWT.\
PATCH & `/api/admin/structures/{id}/status` & `ADMIN` & Validation ou
rejet d'une structure bénéficiaire.\
GET & `/api/needs` & Public & Recherche paginée et filtrage
multicritères.\
POST & `/api/needs` & `BENEFICIARY` & Publication d'un besoin (compte
validé).\
POST & `/api/donations/material` & `DONOR` & Soumission d'un don
matériel (lié ou libre).\
POST & `/api/donations/paypal/orders` & `DONOR` & Création d'une
commande de don PayPal.\
POST & `/api/donations/paypal/orders/{id}/capture` & `DONOR` & Capture
serveur PayPal, génération reçu et événement Kafka.\
POST & `/api/logistics/collections` & `LOGISTICS` & Planification d'une
opération de collecte.\
POST & `/api/logistics/distributions/{id}/confirm` & `BENEFICIARY` &
Confirmation de réception du matériel.\
GET & `/api/analytics/dashboard` & `ADMIN`, `LOGISTICS` & Indicateurs
globaux, par catégorie et région.\
:::

# Stratégie de tests et qualité logicielle

Pour assurer la fiabilité de la plateforme et produire le rapport de
tests attendu parmi les livrables du PFA, trois niveaux de vérification
sont prévus :

- **Tests unitaires (JUnit 5 & Mockito) :** couverture des règles métier
  critiques (calcul des quantités restantes, transitions d'états
  autorisées, génération/validation JWT).

- **Tests d'intégration :** validation des contrôleurs REST (`MockMvc`),
  des repositories JPA, des flux producteurs/consommateurs Kafka
  (`@EmbeddedKafka` ou Testcontainers) et des scénarios de paiement
  complets sur **PayPal Sandbox** (paiement réussi, annulé, doublon
  idempotent).

- **Tests fonctionnels bout-en-bout et API :** collections automatisées
  Postman/Newman validant les parcours multi-rôles (Donateur
  $\rightarrow$ Responsable $\rightarrow$ Bénéficiaire) ainsi que la
  vérification de l'interface React.

- **Documentation technique :** chaque microservice expose sa
  spécification **OpenAPI 3** via `springdoc-openapi`, agrégée dans une
  interface **Swagger UI** unique sur la Gateway.

# Environnement, conteneurisation et déploiement

## Conteneurisation Docker et orchestration locale

Chaque microservice Spring Boot (compilé et exécuté sur **JDK 17 /
JRE 17**) et l'application React (servie par **Nginx**) disposent d'un
`Dockerfile` *multi-stage* optimisé. Un fichier central
`docker-compose.yml` permet de démarrer en une seule commande l'ensemble
de l'écosystème :

- L'instance PostgreSQL initialisant automatiquement les cinq bases
  dédiées.

- Le broker Apache Kafka en mode KRaft (et une interface légère de
  supervision de topics telle que Kafka UI pour le débogage).

- Les services d'infrastructure (`config-server` démarré en priorité
  avec *healthcheck*, `discovery-server`, `api-gateway`), les cinq
  microservices métier et le conteneur Front-End React.

## Gestion de versions, CI et déploiement du prototype

Le code source est hébergé sur **GitHub** selon un workflow structuré
(`main` stable, `develop` d'intégration, branches `feature/*` par
module). Un pipeline **GitHub Actions** exécute automatiquement la
compilation Maven/Vite et les tests unitaires à chaque *Pull Request*.
Le prototype fonctionnel est ensuite déployé sur un serveur cloud / VPS
compatible Docker avec nom de domaine et certificat TLS (Let's Encrypt)
afin de supporter les callbacks HTTPS de PayPal Sandbox lors de la
soutenance.
