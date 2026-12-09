# Pay My Buddy

Application web pour **payer ses amis** et surtout **se prêter de l'argent entre proches sans gêne** :
un échéancier accepté par les deux, des remboursements prélevés automatiquement, la possibilité de
demander un report, et une reconnaissance de dette prête à imprimer.

## Ce qui rend le projet différent

La plupart des applications de paiement entre amis s'arrêtent au virement. Or un prêt entre proches
pose de vrais problèmes : on n'ose pas relancer, on oublie les dates, il n'y a aucune trace écrite.
Pay My Buddy y répond :

| Problème réel                                           | Réponse dans l'application                                                                          |
| ------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| « Je n'ose pas lui rappeler qu'il me doit de l'argent » | Les échéances sont **prélevées automatiquement** chaque matin                                       |
| « On ne s'est jamais mis d'accord sur les dates »       | **Échéancier proposé puis accepté** par les deux personnes                                          |
| « J'ai un imprévu ce mois-ci »                          | **Demande de report** (30 jours max, une fois) que le prêteur accepte ou refuse                     |
| « Il n'y a aucune trace écrite »                        | **Reconnaissance de dette** imprimable (montant en chiffres et en lettres, art. 1376 du Code civil) |
| « Je vais oublier la date »                             | Export **calendrier .ics** avec rappel la veille                                                    |
| « Puis-je lui faire confiance ? »                       | **Score de fiabilité** : % d'échéances payées à temps                                               |

Les prêts sont **sans frais ni intérêts**. Les paiements classiques ont 0,5 % de frais.

## Technologies

| Partie          | Choix                                                                                                |
| --------------- | ---------------------------------------------------------------------------------------------------- |
| API             | Java 17, Spring Boot 3.4, Spring Security 6 (session + cookie HttpOnly + CSRF), Spring Data JPA      |
| Base de données | **PostgreSQL**, schéma versionné avec **Flyway**                                                     |
| Front           | **Angular 20** : composants autonomes, signals, sans zone.js, pages chargées à la demande            |
| Tests           | JUnit 5, MockMvc, H2 en mode PostgreSQL (78 tests, ~97 % de couverture) ; Jasmine/Karma côté Angular |
| Déploiement     | Docker multi-étapes, nginx, Docker Compose, GitHub Actions, analyse Trivy                            |

## Architecture

L'application est découpée en trois parties qui communiquent entre elles.

```mermaid
flowchart LR
    N([Navigateur]) --> F[Front Angular<br/>les pages]
    F -- "requêtes /api" --> A[API Spring Boot<br/>les règles métier]
    A --> B[(PostgreSQL<br/>les données)]
```

- **Le front** affiche les pages et envoie les actions de l'utilisateur à l'API.
- **L'API** vérifie qui est connecté, applique les règles (solde suffisant, échéances…) et répond en JSON.
- **La base de données** conserve les comptes, les paiements et les prêts.

À l'intérieur de l'API, chaque couche a un seul rôle :

```mermaid
flowchart LR
    C[Contrôleurs<br/>reçoivent les requêtes] --> S[Services<br/>appliquent les règles] --> R[Repositories<br/>lisent et écrivent] --> B[(PostgreSQL)]
```

| Dossier                            | Contenu                                     |
| ---------------------------------- | ------------------------------------------- |
| `src/main/java/.../web`            | contrôleurs REST                            |
| `src/main/java/.../service`        | paiements, prêts, prélèvements automatiques |
| `src/main/java/.../model`          | entités (utilisateur, prêt, échéance…)      |
| `src/main/resources/db/migration`  | scripts de création des tables (Flyway)     |
| `frontend/src/app/features`        | une page Angular par dossier                |

## Base de données

Le schéma de la base de données repose sur cinq entités :

- **User** : les informations des utilisateurs, telles que le nom, l'email, le mot de passe (chiffré) et le solde.
- **User_Connections** : les liens d'amitié entre les utilisateurs.
- **Transaction** : chaque mouvement d'argent, avec le montant, les frais, la date et une description.
- **Loan** : un prêt entre deux amis, avec le montant, le motif, le nombre d'échéances et son état.
- **Loan_Installment** : une échéance de remboursement d'un prêt, avec sa date, son montant et son état.

Les relations entre ces entités sont les suivantes :

- Un utilisateur peut être connecté à plusieurs autres utilisateurs.
- Un utilisateur peut réaliser plusieurs transactions, soit en envoyant, soit en recevant de l'argent.
- Chaque transaction est associée à un expéditeur et un destinataire.
- Un prêt relie toujours deux utilisateurs : un prêteur et un emprunteur.
- Un prêt est découpé en une ou plusieurs échéances (12 au maximum).
- Chaque versement ou remboursement d'un prêt apparaît aussi comme une transaction liée à ce prêt.

### Diagramme UML

Il montre les relations entre les différentes entités et leurs éléments.

```mermaid
classDiagram
    direction LR
    class User {
        username
        email
        password
        balance
    }
    class UserConnection {
        createdAt
    }
    class Transaction {
        amount
        fee
        description
        createdAt
    }
    class Loan {
        principal
        purpose
        installmentCount
        status
    }
    class LoanInstallment {
        number
        dueDate
        amount
        status
    }

    User "1" -- "0..*" UserConnection : ajoute un ami
    UserConnection "0..*" -- "1" User : ami ajouté
    User "1" -- "0..*" Transaction : envoie / reçoit
    User "1" -- "0..*" Loan : prête / emprunte
    Loan "1" *-- "1..12" LoanInstallment : se rembourse en
    Loan "0..1" -- "0..*" Transaction : génère
```

### Diagramme MPD

Il montre comment les données de l'application sont structurées et liées
(PK = clé primaire, FK = clé étrangère vers une autre table).

```mermaid
erDiagram
    users ||--o{ user_connections : "ajoute"
    users ||--o{ user_connections : "est ajouté"
    users ||--o{ transactions : "envoie / reçoit"
    users ||--o{ loans : "prête / emprunte"
    loans ||--|{ loan_installments : "contient"
    loans |o--o{ transactions : "génère"

    users {
        BIGINT id PK
        VARCHAR username
        VARCHAR email "unique"
        VARCHAR password_hash
        NUMERIC balance "jamais négatif"
    }
    user_connections {
        BIGINT user_id PK, FK
        BIGINT connection_id PK, FK
    }
    transactions {
        BIGINT id PK
        BIGINT sender_id FK
        BIGINT receiver_id FK
        BIGINT loan_id FK "facultatif"
        NUMERIC amount
        NUMERIC fee
        VARCHAR description
    }
    loans {
        BIGINT id PK
        BIGINT lender_id FK
        BIGINT borrower_id FK
        NUMERIC principal
        VARCHAR purpose
        VARCHAR status
    }
    loan_installments {
        BIGINT id PK
        BIGINT loan_id FK
        DATE due_date
        NUMERIC amount
        VARCHAR status
    }
```

## Lancer le projet en local

Prérequis : Java 17, Node 22, PostgreSQL.

```powershell
# 1. Créer la base et l'utilisateur (demande le mot de passe "postgres", remplit .env)
powershell -ExecutionPolicy Bypass -File database\installer-base-locale.ps1

# 2. API (port 8081, profil dev : comptes de démonstration créés automatiquement)
mvn spring-boot:run

# 3. Front (port 4200, /api relayé vers 8081)
cd frontend; npm install; npm start
```

Ouvrir http://localhost:4200. Comptes de démonstration : `alice@demo.fr`, `bob@demo.fr`, `chloe@demo.fr`
(mot de passe `demo1234`), accessibles aussi en un clic sur la page de connexion.

## Lancer avec Docker

Créer un fichier `.env` à côté de `docker-compose.yml` (il n'est jamais versionné) :

```properties
POSTGRES_PASSWORD=choisir-un-mot-de-passe
# true si le site est servi en HTTPS
SESSION_COOKIE_SECURE=false
# true pour créer les comptes de démonstration
DEMO_DATA=true
```

```bash
docker compose up -d --build paymybuddy-web
```

Application disponible sur http://localhost:8081.

## Tests

```bash
mvn verify                       # API : tests + contrôle de couverture (≥ 90 % lignes)
cd frontend && npm run test:ci   # Angular
```
