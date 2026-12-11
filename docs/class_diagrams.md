# Diagrammes de Classes UML — MadrassaSolidarité

Modèle de domaine complet découpé en **3 sous-diagrammes Mermaid** alignés sur l'architecture microservices (**Spring Boot 3 / Java 17 / Spring Data JPA / PostgreSQL 16 / Apache Kafka**).

## Règles d'implémentation transverses

- **Héritage obligatoire (`BaseEntity`)** : toutes les entités JPA persistantes héritent de la classe abstraite `BaseEntity` (définie dans `common-lib` avec `@MappedSuperclass` et `@EntityListeners(AuditingEntityListener.class)`) pour garantir l'identifiant `UUID`, l'horodatage (`createdAt`, `updatedAt`), l'audit auteur (`createdBy`, `updatedBy`) et la suppression logique (`deleted`).
- **Database-per-Service** : chaque microservice possède sa propre base PostgreSQL. Les relations inter-services représentées par des classes `<<reference>>` se traduisent en base par des colonnes `UUID` sans contrainte de clé étrangère SQL inter-bases.
- **Événements Kafka** :
  - `structure.validated` (`auth-user-service` → `analytics-audit-service`)
  - `donation.paypal.completed` (`donation-service` → `need-service`, `analytics-audit-service`)
  - `donation.material.updated` (`donation-service` → `need-service`, `analytics-audit-service`)
  - `logistics.delivery.confirmed` (`logistics-service` → `donation-service`, `need-service`, `analytics-audit-service`)

---

## Sous-diagramme 1 — Utilisateurs, Sécurité JWT & Besoins Scolaires

Microservices concernés : **`auth-user-service`** (`db_auth`) et **`need-service`** (`db_needs`).

```mermaid
classDiagram
    direction TB

    class BaseEntity {
        <<abstract>>
        +UUID id
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
        +String createdBy
        +String updatedBy
        +boolean deleted
    }

    class Role {
        <<enumeration>>
        DONOR
        BENEFICIARY
        LOGISTICS
        ADMIN
    }

    class StructureType {
        <<enumeration>>
        SCHOOL
        ASSOCIATION
    }

    class ValidationStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
    }

    class PriorityLevel {
        <<enumeration>>
        LOW
        MEDIUM
        HIGH
        URGENT
    }

    class NeedStatus {
        <<enumeration>>
        OPEN
        PARTIALLY_COVERED
        SATISFIED
        CLOSED
        CANCELLED
    }

    class User {
        +String firstName
        +String lastName
        +String email
        +String passwordHash
        +String phone
        +Role role
        +boolean enabled
        +authenticate() boolean
        +updateProfile() void
    }

    class RefreshToken {
        +String token
        +LocalDateTime expiresAt
        +boolean revoked
        +isExpired() boolean
    }

    class BeneficiaryStructure {
        +String name
        +StructureType type
        +String region
        +String province
        +String city
        +String address
        +String documentUrl
        +ValidationStatus validationStatus
        +String rejectionReason
        +approve() void
        +reject(String reason) void
    }

    class Category {
        +String name
        +String description
        +boolean active
    }

    class Need {
        +UUID beneficiaryStructureId
        +String title
        +String description
        +Integer requiredQuantity
        +Integer coveredQuantity
        +BigDecimal targetAmount
        +BigDecimal collectedAmount
        +boolean acceptsFinancial
        +String region
        +String province
        +String city
        +PriorityLevel priority
        +NeedStatus status
        +updateCoverage() void
        +cancel() void
    }

    BaseEntity <|-- User
    BaseEntity <|-- RefreshToken
    BaseEntity <|-- BeneficiaryStructure
    BaseEntity <|-- Category
    BaseEntity <|-- Need

    User "1" *-- "0..*" RefreshToken : possede
    BeneficiaryStructure "1" *-- "0..*" Need : publie
    Category "1" o-- "0..*" Need : classe
    User "1" --> "0..1" BeneficiaryStructure : represente

    User ..> Role
    BeneficiaryStructure ..> StructureType
    BeneficiaryStructure ..> ValidationStatus
    Need ..> PriorityLevel
    Need ..> NeedStatus
```

---

## Sous-diagramme 2 — Dons Matériels & Paiements en ligne PayPal

Microservice concerné : **`donation-service`** (`db_donations`).

```mermaid
classDiagram
    direction TB

    class BaseEntity {
        <<abstract>>
        +UUID id
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
        +String createdBy
        +String updatedBy
        +boolean deleted
    }

    class ItemCondition {
        <<enumeration>>
        NEW
        GOOD_CONDITION
    }

    class MaterialDonationStatus {
        <<enumeration>>
        PROPOSED
        ACCEPTED
        REJECTED
        IN_COLLECTION
        DISTRIBUTED
    }

    class PayPalDonationStatus {
        <<enumeration>>
        INITIATED
        PENDING
        COMPLETED
        FAILED
        CANCELLED
        REFUNDED
    }

    class Donation {
        <<abstract>>
        +UUID donorId
        +UUID needId
        +String notes
    }

    class MaterialDonation {
        +UUID categoryId
        +String description
        +ItemCondition condition
        +Integer proposedQuantity
        +Integer acceptedQuantity
        +String pickupCity
        +MaterialDonationStatus status
        +accept(Integer qty) void
        +reject() void
    }

    class PayPalDonation {
        +BigDecimal amount
        +String currency
        +BigDecimal equivalentMad
        +String paypalOrderId
        +String paypalCaptureId
        +PayPalDonationStatus status
        +LocalDateTime paidAt
        +markCompleted(String captureId) void
        +markRefunded() void
    }

    class Receipt {
        +String receiptNumber
        +BigDecimal amount
        +String currency
        +LocalDateTime issuedAt
        +String pdfUrl
        +generatePdf() byte[]
    }

    class User {
        <<reference>>
        +UUID id
    }

    class Need {
        <<reference>>
        +UUID id
    }

    class Category {
        <<reference>>
        +UUID id
    }

    BaseEntity <|-- Donation
    BaseEntity <|-- Receipt

    Donation <|-- MaterialDonation
    Donation <|-- PayPalDonation

    PayPalDonation "1" *-- "0..1" Receipt : genere
    User "1" --> "0..*" Donation : effectue
    Donation "0..*" --> "0..1" Need : couvre
    MaterialDonation "0..*" --> "1" Category : appartient a

    MaterialDonation ..> ItemCondition
    MaterialDonation ..> MaterialDonationStatus
    PayPalDonation ..> PayPalDonationStatus
```

---

## Sous-diagramme 3 — Logistique (Collecte & Distribution), Statistiques & Audit

Microservices concernés : **`logistics-service`** (`db_logistics`) et **`analytics-audit-service`** (`db_analytics`).

```mermaid
classDiagram
    direction TB

    class BaseEntity {
        <<abstract>>
        +UUID id
        +LocalDateTime createdAt
        +LocalDateTime updatedAt
        +String createdBy
        +String updatedBy
        +boolean deleted
    }

    class CollectionStatus {
        <<enumeration>>
        PLANNED
        IN_PROGRESS
        COMPLETED
        CANCELLED
    }

    class CollectionOperation {
        +String title
        +LocalDateTime scheduledDate
        +String pickupZone
        +UUID coordinatorId
        +CollectionStatus status
        +startCollection() void
        +completeCollection() void
    }

    class Distribution {
        +UUID donationId
        +UUID beneficiaryStructureId
        +Integer allocatedQuantity
        +String sourceType
        +LocalDateTime distributionDate
    }

    class ReceptionConfirmation {
        +Integer receivedQuantity
        +LocalDateTime receivedAt
        +String comment
        +UUID confirmedByUserId
    }

    class StatusAuditLog {
        +String entityType
        +UUID entityId
        +String oldStatus
        +String newStatus
        +UUID actorId
        +LocalDateTime changedAt
        +String comment
    }

    class DailyMetricSnapshot {
        +LocalDate snapshotDate
        +String region
        +String categoryName
        +Integer satisfiedNeedsCount
        +Integer pendingNeedsCount
        +Integer totalMaterialUnits
        +BigDecimal totalPaypalAmount
    }

    class User {
        <<reference>>
        +UUID id
    }

    class MaterialDonation {
        <<reference>>
        +UUID id
    }

    class Donation {
        <<reference>>
        +UUID id
    }

    class BeneficiaryStructure {
        <<reference>>
        +UUID id
    }

    BaseEntity <|-- CollectionOperation
    BaseEntity <|-- Distribution
    BaseEntity <|-- ReceptionConfirmation
    BaseEntity <|-- StatusAuditLog
    BaseEntity <|-- DailyMetricSnapshot

    Distribution "1" *-- "0..1" ReceptionConfirmation : confirmee par
    CollectionOperation "0..1" o-- "1..*" MaterialDonation : regroupe

    User "1" --> "0..*" CollectionOperation : planifie
    Donation "1" --> "0..*" Distribution : affecte a
    Distribution "0..*" --> "1" BeneficiaryStructure : destine a

    CollectionOperation ..> CollectionStatus
```
