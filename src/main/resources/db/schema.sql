-- ============================================================
-- PAIE 237 - Schema SQLite (version 1)
-- Montants en francs CFA entiers (INTEGER)
-- Dates au format ISO 8601 (TEXT)
-- ============================================================

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

-- ------------------------------------------------------------
-- Entreprise et utilisateurs
-- ------------------------------------------------------------
CREATE TABLE entreprise (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    nom               TEXT NOT NULL,
    adresse           TEXT,
    ville             TEXT,
    telephone         TEXT,
    email             TEXT,
    num_contribuable  TEXT,
    num_cnps          TEXT,
    logo_path         TEXT,
    created_at        TEXT NOT NULL DEFAULT (datetime('now'))
);

CREATE TABLE utilisateur (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    login              TEXT NOT NULL UNIQUE,
    mot_de_passe_hash  TEXT NOT NULL,
    nom_complet        TEXT NOT NULL,
    role               TEXT NOT NULL CHECK (role IN ('ADMIN', 'COMPTABLE')),
    actif              INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1)),
    tentatives         INTEGER NOT NULL DEFAULT 0,
    verrouille_jusqua  TEXT,
    derniere_connexion TEXT,
    created_at         TEXT NOT NULL DEFAULT (datetime('now'))
);

-- ------------------------------------------------------------
-- Employes et contrats
-- ------------------------------------------------------------
CREATE TABLE employe (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    matricule           TEXT NOT NULL UNIQUE,
    nom                 TEXT NOT NULL,
    prenom              TEXT NOT NULL,
    date_naissance      TEXT,
    sexe                TEXT CHECK (sexe IN ('M', 'F')),
    situation_familiale TEXT,
    nombre_enfants      INTEGER NOT NULL DEFAULT 0 CHECK (nombre_enfants >= 0),
    adresse             TEXT,
    telephone           TEXT,
    email               TEXT,
    num_cnps            TEXT,
    num_contribuable    TEXT,
    banque              TEXT,
    num_compte          TEXT,
    date_embauche       TEXT NOT NULL,
    statut              TEXT NOT NULL DEFAULT 'ACTIF'
                        CHECK (statut IN ('ACTIF', 'SUSPENDU', 'SORTI')),
    archive             INTEGER NOT NULL DEFAULT 0 CHECK (archive IN (0, 1)),
    created_at          TEXT NOT NULL DEFAULT (datetime('now')),
    updated_at          TEXT
);

CREATE TABLE contrat (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    employe_id    INTEGER NOT NULL REFERENCES employe(id) ON DELETE RESTRICT,
    type          TEXT NOT NULL CHECK (type IN ('CDI', 'CDD', 'STAGE')),
    date_debut    TEXT NOT NULL,
    date_fin      TEXT,
    salaire_base  INTEGER NOT NULL CHECK (salaire_base > 0),
    poste         TEXT,
    service       TEXT,
    categorie     TEXT,
    actif         INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1)),
    created_at    TEXT NOT NULL DEFAULT (datetime('now')),
    CHECK (date_fin IS NULL OR date_fin >= date_debut),
    CHECK (type <> 'CDD' OR date_fin IS NOT NULL)
);

-- Un seul contrat actif par employe a une date donnee.
CREATE UNIQUE INDEX ux_contrat_actif
    ON contrat(employe_id)
    WHERE actif = 1;

-- ------------------------------------------------------------
-- Rubriques et periodes
-- ------------------------------------------------------------
CREATE TABLE rubrique (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    code        TEXT NOT NULL UNIQUE,
    libelle     TEXT NOT NULL,
    type        TEXT NOT NULL CHECK (type IN ('GAIN', 'RETENUE', 'INFORMATION')),
    imposable   INTEGER NOT NULL DEFAULT 1 CHECK (imposable IN (0, 1)),
    soumis_cnps INTEGER NOT NULL DEFAULT 1 CHECK (soumis_cnps IN (0, 1)),
    soumis_cfc  INTEGER NOT NULL DEFAULT 1 CHECK (soumis_cfc IN (0, 1)),
    multiple    INTEGER NOT NULL DEFAULT 0 CHECK (multiple IN (0, 1)),
    ordre       INTEGER NOT NULL DEFAULT 0,
    actif       INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1))
);

CREATE TABLE periode_paie (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    annee           INTEGER NOT NULL CHECK (annee >= 2000),
    mois            INTEGER NOT NULL CHECK (mois BETWEEN 1 AND 12),
    date_debut      TEXT NOT NULL,
    date_fin        TEXT NOT NULL,
    statut          TEXT NOT NULL DEFAULT 'BROUILLON'
                    CHECK (statut IN ('BROUILLON', 'CALCULEE', 'VALIDEE', 'CLOTUREE')),
    date_calcul     TEXT,
    date_validation TEXT,
    date_cloture    TEXT,
    valide_par      INTEGER REFERENCES utilisateur(id) ON DELETE SET NULL,
    created_at      TEXT NOT NULL DEFAULT (datetime('now')),
    UNIQUE (annee, mois),
    CHECK (date_fin >= date_debut)
);

-- ------------------------------------------------------------
-- Elements de paie
-- ------------------------------------------------------------
CREATE TABLE element_paie (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    employe_id   INTEGER NOT NULL REFERENCES employe(id) ON DELETE RESTRICT,
    periode_id   INTEGER NOT NULL REFERENCES periode_paie(id) ON DELETE CASCADE,
    rubrique_id  INTEGER NOT NULL REFERENCES rubrique(id) ON DELETE RESTRICT,
    ligne_no     INTEGER NOT NULL DEFAULT 1 CHECK (ligne_no >= 1),
    base         INTEGER NOT NULL DEFAULT 0 CHECK (base >= 0),
    quantite     NUMERIC NOT NULL DEFAULT 1 CHECK (quantite >= 0),
    taux         NUMERIC,
    montant      INTEGER NOT NULL CHECK (montant >= 0),
    commentaire  TEXT,
    created_at   TEXT NOT NULL DEFAULT (datetime('now')),
    created_by   INTEGER REFERENCES utilisateur(id) ON DELETE SET NULL,
    UNIQUE (employe_id, periode_id, rubrique_id, ligne_no)
);

-- ------------------------------------------------------------
-- Bulletins et lignes figees
-- ------------------------------------------------------------
CREATE TABLE bulletin (
    id                     INTEGER PRIMARY KEY AUTOINCREMENT,
    employe_id             INTEGER NOT NULL REFERENCES employe(id) ON DELETE RESTRICT,
    periode_id             INTEGER NOT NULL REFERENCES periode_paie(id) ON DELETE RESTRICT,
    numero                 TEXT NOT NULL UNIQUE,
    date_edition           TEXT,
    brut                   INTEGER NOT NULL DEFAULT 0 CHECK (brut >= 0),
    cotisations_salarie    INTEGER NOT NULL DEFAULT 0 CHECK (cotisations_salarie >= 0),
    cfc_salarie            INTEGER NOT NULL DEFAULT 0 CHECK (cfc_salarie >= 0),
    irpp                   INTEGER NOT NULL DEFAULT 0 CHECK (irpp >= 0),
    cac                    INTEGER NOT NULL DEFAULT 0 CHECK (cac >= 0),
    autres_retenues        INTEGER NOT NULL DEFAULT 0 CHECK (autres_retenues >= 0),
    net                    INTEGER NOT NULL DEFAULT 0 CHECK (net >= 0),
    cotisations_patronales INTEGER NOT NULL DEFAULT 0 CHECK (cotisations_patronales >= 0),
    cout_employeur         INTEGER NOT NULL DEFAULT 0 CHECK (cout_employeur >= 0),
    statut                 TEXT NOT NULL DEFAULT 'CALCULE'
                           CHECK (statut IN ('CALCULE', 'VALIDE', 'CLOTURE')),
    pdf_path               TEXT,
    created_at             TEXT NOT NULL DEFAULT (datetime('now')),
    UNIQUE (employe_id, periode_id)
);

CREATE TABLE ligne_bulletin (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    bulletin_id   INTEGER NOT NULL REFERENCES bulletin(id) ON DELETE CASCADE,
    code_rubrique TEXT NOT NULL,
    libelle       TEXT NOT NULL,
    sens          TEXT NOT NULL CHECK (sens IN ('GAIN', 'RETENUE')),
    base          INTEGER NOT NULL DEFAULT 0 CHECK (base >= 0),
    taux          NUMERIC,
    montant       INTEGER NOT NULL CHECK (montant >= 0),
    ordre         INTEGER NOT NULL DEFAULT 0
);

-- ------------------------------------------------------------
-- Referentiels versionnes
-- ------------------------------------------------------------
CREATE TABLE parametre_paie (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    code           TEXT NOT NULL,
    libelle        TEXT NOT NULL,
    assiette       TEXT NOT NULL
                   CHECK (assiette IN ('BRUT', 'BRUT_PLAFONNE', 'BRUT_ARRONDI_MILLIER', 'IRPP')),
    taux_salarie   NUMERIC NOT NULL DEFAULT 0 CHECK (taux_salarie >= 0),
    taux_patronal  NUMERIC NOT NULL DEFAULT 0 CHECK (taux_patronal >= 0),
    plafond        INTEGER,
    date_debut     TEXT NOT NULL,
    date_fin       TEXT,
    actif          INTEGER NOT NULL DEFAULT 1 CHECK (actif IN (0, 1)),
    UNIQUE (code, date_debut),
    CHECK (date_fin IS NULL OR date_fin >= date_debut)
);

CREATE TABLE bareme_irpp (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    borne_min   INTEGER NOT NULL CHECK (borne_min >= 0),
    borne_max   INTEGER,
    taux        NUMERIC NOT NULL CHECK (taux >= 0 AND taux <= 1),
    date_debut  TEXT NOT NULL,
    date_fin    TEXT,
    CHECK (borne_max IS NULL OR borne_max > borne_min),
    CHECK (date_fin IS NULL OR date_fin >= date_debut),
    UNIQUE (borne_min, date_debut)
);

-- ------------------------------------------------------------
-- Journal d'audit immuable
-- ------------------------------------------------------------
CREATE TABLE journal_audit (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    utilisateur_id INTEGER REFERENCES utilisateur(id) ON DELETE SET NULL,
    action         TEXT NOT NULL,
    entite         TEXT NOT NULL,
    entite_id      INTEGER,
    valeur_avant   TEXT,
    valeur_apres   TEXT,
    horodatage     TEXT NOT NULL DEFAULT (datetime('now')),
    machine        TEXT,
    description    TEXT
);

CREATE TRIGGER trg_audit_no_update
BEFORE UPDATE ON journal_audit
BEGIN
    SELECT RAISE(ABORT, 'journal_audit immuable');
END;

CREATE TRIGGER trg_audit_no_delete
BEFORE DELETE ON journal_audit
BEGIN
    SELECT RAISE(ABORT, 'journal_audit immuable');
END;

-- ------------------------------------------------------------
-- Parametres applicatifs
-- ------------------------------------------------------------
CREATE TABLE parametre_app (
    cle         TEXT PRIMARY KEY,
    valeur      TEXT NOT NULL,
    description TEXT
);

-- ------------------------------------------------------------
-- Index
-- ------------------------------------------------------------
CREATE INDEX ix_contrat_employe       ON contrat(employe_id);
CREATE INDEX ix_element_employe_periode ON element_paie(employe_id, periode_id);
CREATE INDEX ix_element_periode       ON element_paie(periode_id);
CREATE INDEX ix_bulletin_periode      ON bulletin(periode_id);
CREATE INDEX ix_bulletin_employe      ON bulletin(employe_id);
CREATE INDEX ix_ligne_bulletin        ON ligne_bulletin(bulletin_id);
CREATE INDEX ix_parametre_code        ON parametre_paie(code, date_debut, date_fin);
CREATE INDEX ix_bareme_date           ON bareme_irpp(date_debut, date_fin);
CREATE INDEX ix_audit_date            ON journal_audit(horodatage);
CREATE INDEX ix_audit_entite          ON journal_audit(entite, entite_id);

-- ------------------------------------------------------------
-- Vue de l'etat des paies
-- ------------------------------------------------------------
CREATE VIEW vue_etat_paie AS
SELECT
    p.annee,
    p.mois,
    e.matricule,
    e.nom,
    e.prenom,
    b.numero,
    b.brut,
    b.cotisations_salarie,
    b.cfc_salarie,
    b.irpp,
    b.cac,
    b.autres_retenues,
    b.net,
    b.cotisations_patronales,
    b.cout_employeur,
    b.statut
FROM bulletin b
JOIN employe e      ON e.id = b.employe_id
JOIN periode_paie p ON p.id = b.periode_id
ORDER BY p.annee, p.mois, e.matricule;

-- ------------------------------------------------------------
-- Donnees de reference initiales
-- ------------------------------------------------------------
INSERT INTO rubrique (code, libelle, type, imposable, soumis_cnps, soumis_cfc, multiple, ordre) VALUES
('SALAIRE_BASE', 'Salaire de base',            'GAIN',    1, 1, 1, 0, 10),
('PRIME',        'Prime imposable',            'GAIN',    1, 1, 1, 1, 20),
('INDEMNITE',    'Indemnite imposable',        'GAIN',    1, 1, 1, 1, 30),
('HEURE_SUP',    'Heures supplementaires',     'GAIN',    1, 1, 1, 1, 40),
('ABSENCE',      'Absence non payee',          'RETENUE', 0, 1, 1, 0, 50),
('AVANCE',       'Avance sur salaire',         'RETENUE', 0, 0, 0, 1, 60),
('CNPS_PENSION', 'CNPS - pension',             'RETENUE', 0, 0, 0, 0, 70),
('CFC',          'Credit foncier',             'RETENUE', 0, 0, 0, 0, 80),
('IRPP',         'Impot sur le revenu',        'RETENUE', 0, 0, 0, 0, 90),
('CAC',          'Centimes additionnels',      'RETENUE', 0, 0, 0, 0, 100);

PRAGMA user_version = 1;
