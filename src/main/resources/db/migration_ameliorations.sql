-- =====================================================================
-- Migration d'une base MySQL EXISTANTE après les améliorations
-- (sécurité / cohérence des données).
--
-- Ce script n'est PAS exécuté automatiquement. Avec ddl-auto=update,
-- Hibernate ajoute les colonnes manquantes mais ne modifie jamais le
-- type d'une colonne existante : il faut donc l'appliquer à la main,
-- une seule fois, après une sauvegarde :
--   mysqldump -u root -p pay_my_buddy > sauvegarde.sql
--   mysql -u root -p pay_my_buddy < migration_ameliorations.sql
-- =====================================================================

-- 1. Montant des transactions : 2 décimales (était DECIMAL(10,1) si la table a été créée par Hibernate)
ALTER TABLE transaction MODIFY amount DECIMAL(10, 2) NOT NULL;

-- 2. Frais de 0,5 % désormais enregistrés avec chaque transaction
--    (à ignorer si Hibernate a déjà ajouté la colonne : erreur "Duplicate column name")
ALTER TABLE transaction ADD COLUMN fee DECIMAL(10, 2) NULL AFTER amount;

-- 3. Email unique et obligatoire.
--    Inutile si la table a été créée avec script.sql (l'email y est déjà UNIQUE NOT NULL).
--    Vérifier d'abord qu'il n'existe aucun doublon (le résultat doit être vide) :
SELECT email, COUNT(*) AS nb FROM user GROUP BY email HAVING nb > 1;
--    Puis :
ALTER TABLE user MODIFY email VARCHAR(100) NOT NULL;
ALTER TABLE user ADD CONSTRAINT uk_user_email UNIQUE (email);
