# Pay My Buddy

Application web pour **payer ses amis** et surtout **se prêter de l'argent entre proches sans gêne** :
un échéancier accepté par les deux, des remboursements prélevés automatiquement, la possibilité de
demander un report, et une reconnaissance de dette prête à imprimer.

> Projet d'étude OpenClassrooms (P6), repensé pour un portfolio. Non commercialisé.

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

```
navigateur ──► nginx (Angular + relais /api) ──► API Spring Boot ──► PostgreSQL
```

```
src/main/java/.../
  model/          entités et règles métier (Loan, LoanInstallment, LoanSchedule...)
  service/        cas d'usage transactionnels (paiements, prêts, prélèvements)
  web/            contrôleurs REST + gestion des erreurs (Problem Details RFC 9457)
  security/       configuration Spring Security, limite des tentatives de connexion
  dto/            objets échangés avec le front (records Java)
src/main/resources/db/migration/   scripts Flyway (V1 schéma, V2 prêts)
frontend/src/app/
  core/           services HTTP, authentification, gardes, intercepteur
  features/       une page par dossier (auth, transfer, loans, connections, profile)
  shared/         icônes, libellés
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

```bash
cp .env.example .env     # puis renseigner POSTGRES_PASSWORD
docker compose up -d --build paymybuddy-web
```

Application disponible sur http://localhost:8081.

## Tests

```bash
mvn verify                       # API : tests + contrôle de couverture (≥ 90 % lignes)
cd frontend && npm run test:ci   # Angular
```
