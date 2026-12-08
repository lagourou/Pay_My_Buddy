-- =====================================================================
-- Création de la base PostgreSQL locale de Pay My Buddy.
-- Ré-exécutable sans risque : ne crée que ce qui manque.
--
-- Utilisation (le plus simple) : database\installer-base-locale.ps1
-- Ou à la main : psql -U postgres -h localhost -v mdp=MOT_DE_PASSE -f database/creer-base-locale.sql
--
-- Les tables ne sont PAS créées ici : Flyway le fait au démarrage de l'application.
-- =====================================================================

-- Compte dédié à l'application (jamais le super-utilisateur "postgres")
SELECT format('CREATE ROLE paymybuddy LOGIN PASSWORD %L', :'mdp')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'paymybuddy') \gexec

-- (Re)définit le mot de passe, pour qu'il corresponde toujours à celui du fichier .env
SELECT format('ALTER ROLE paymybuddy PASSWORD %L', :'mdp') \gexec

SELECT 'CREATE DATABASE paymybuddy OWNER paymybuddy ENCODING ''UTF8'''
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'paymybuddy') \gexec
