# PAIE 237 — Design System

> Payroll for Cameroonian SMEs. Calm, precise, trustworthy. Desktop-first.
> This document is the brand contract. If a value is missing, use the closest
> token below; never invent a new color, radius or font size.

## 1. Brand & atmosphere

PAIE 237 is a payroll management desktop app for Cameroonian SMEs. The user is a
payroll clerk or accountant who repeats a monthly cycle under legal and financial
pressure. The interface must feel **calm, exact and auditable**, not playful.

- Light theme only. Deep navy for structure and authority, orange for the one
  primary action on a screen.
- Dense but breathable: desktop users scan tables all day. Prefer 48 px rows,
  14 px body text, generous section spacing.
- No gradients inside content. No glassmorphism. No decorative illustrations.
  No oversized marketing hero on app screens.
- The only gradient allowed is the login background (navy depth).
- Every number must look computed, not decorated: right-aligned, tabular,
  thousands separated, unit in the header.
- French copy, sentence case, payroll vocabulary. No exclamation marks.

## 2. Color tokens

| Token | Hex | Usage |
|---|---|---|
| `navy` | `#0B2447` | Sidebar, headings, primary text, chart primary |
| `navy-soft` | `#12325C` | Sidebar hover, secondary dark surface |
| `orange` | `#F28C28` | Primary CTA, active nav, selected bar |
| `orange-hover` | `#E07B1A` | Primary CTA hover |
| `orange-soft` | `#FFF1DF` | Selected row tint, soft accent background |
| `page` | `#F5F7FB` | App background |
| `surface` | `#FFFFFF` | Cards, tables, modals |
| `surface-alt` | `#FAFBFD` | Table header, subtle bands |
| `border` | `#E8EDF5` | Card and table borders |
| `border-strong` | `#7A8CA3` | Inputs, focus-adjacent borders |
| `text` | `#0B2447` | Body and headings |
| `muted` | `#5B6B80` | Secondary text, labels, metadata |
| `muted-light` | `#64748B` | Placeholders, subtle dots |
| `success` | `#15803D` | Success text |
| `success-bg` | `#F0FDF4` | Success banner |
| `warning` | `#8B6121` | Warning text |
| `warning-bg` | `#FFF7E8` | Warning banner |
| `danger` | `#B91C1C` | Error text, destructive action |
| `danger-bg` | `#FEF2F2` | Error banner |
| `info` | `#1D4ED8` | Informational text |
| `info-bg` | `#EFF6FF` | Info banner |
| `chart-1` | `#CAD7E8` | Inactive bars |
| `chart-2` | `#F28C28` | Current month bar |
| `chart-3` | `#15803D` | Net / positive line |
| `chart-4` | `#0B2447` | Gross / totals |
| `focus` | `#0B2447` | Focus ring on light surfaces |
| `focus-on-dark` | `#F28C28` | Focus ring on navy surfaces |

Contrast rules: body text on white ≥ 4.5:1; secondary text on `page` ≥ 4.5:1;
UI borders and focus ≥ 3:1; never white text on orange; use navy text on
orange. Status is never color-only: pair it with a label or icon.

## 3. Typography

Font: **Inter** (fallback: system-ui, Segoe UI, Arial). Load locally; no CDN.

| Style | Size / line | Weight | Usage |
|---|---|---|---|
| `display` | 44/52 | 700 | Login title, rare |
| `page-title` | 28/36 | 700 | Screen title |
| `section` | 20/28 | 600 | Card title |
| `card-title` | 16/24 | 600 | Card header |
| `body` | 14/20 | 400 | Body, nav, table |
| `body-strong` | 14/20 | 600 | Names, key values |
| `small` | 12/16 | 400/500 | Metadata, helpers |
| `label` | 10/14 | 700 | Uppercase labels, table headers, eyebrow |
| `kpi` | 32/40 | 700 | KPI values |
| `money` | 14/20 | 500/600 | Amounts, right aligned |
| `mono` | 13/18 | 500 | Matricule, IDs, numbers in debug |

Rules: uppercase labels get `letter-spacing: 0.08em`. Do not use more than three
weights on one screen. Money uses a narrow no-break space (`450 000`), FCFA in
the column header, not repeated in every cell. Dates `dd/MM/yyyy`.

## 4. Spacing, grid and shape

- Base grid: 8 px. Allowed steps: 4, 8, 12, 16, 20, 24, 32, 40, 48, 64.
- Sidebar: 236 px. Top bar: 76 px. Content padding: 32 px. Content max width:
  1200 px, centered.
- Card gap: 24 px. Card padding: 24 px. Card radius: 12 px.
- Control height: 40 px. Control radius: 8 px. Button radius: 8 px.
- Table header: 44 px. Table row: 48 px (comfortable density: 56 px). Table
  cell horizontal padding: 16 px.
- Sidebar nav item: 48 px high, radius 10 px, 12 px horizontal padding.
- Modal width: 560 px (small 480, large 720); radius 16 px; padding 32 px.
- Drawer width: 480 px; full height; radius 0.
- Shadows:
  - card: `0 1px 2px rgba(11,36,71,.04), 0 2px 8px rgba(11,36,71,.04)`
  - modal: `0 24px 48px rgba(11,36,71,.18)`
  - sidebar: none (flat navy)
- Borders: 1 px `border`; inputs 1 px `border-strong`.
- Focus: 2 px solid `focus` (navy); on navy backgrounds use `focus-on-dark`
  (orange); on orange backgrounds use navy.

## 5. Shell

**Sidebar (236 px, navy):**
1. Brand block: orange rounded square 40×40 with "P237" or the PAIE 237 mark;
   wordmark "PAIE 237" white 16/24 700; eyebrow "GESTION DE LA PAIE" 9/12
   600, `#A9C1D3`, letter-spacing 0.08em.
2. Company card: "LES ATELIERS DU WOURI", "Douala, Cameroun", soft navy
   `#12325C` card, radius 10, padding 12.
3. Nav: Tableau de bord, Employés, Éléments de paie, Calcul de la paie,
   État des paies, Fiches de paie, Paramètres. Icon 18 px, label 14/20.
   Active: orange background, navy text, radius 10. Hover: `#12325C`.
4. Spacer.
5. Footer: "Un mois de paie serein." / "Vos données, en toute confiance."
   11/16 `#A9C1D3`; logout row with icon.

**Top bar (76 px, surface):**
- Page title 20/28 600 on the left (the sidebar already carries the section;
  the top bar title is the current screen).
- Right: period selector (calendar icon + "Novembre 2026" + chevron), notification
  bell with orange count badge, user block (name 13/18 600, role 11/16 muted,
  chevron). Separator 1 px `border` under the bar.
- The period selector is global and always visible; changing period warns about
  unsaved changes.

**Content:** page background `page`; title block 28/36 700 + subtitle 14/20
muted; primary action on the right; cards below.

## 6. Components

Every component must define: default, hover, focus-visible, active, disabled,
loading, error, selected (where relevant). No component may rely on color alone.

### Buttons
- Primary: orange background, navy text, 40 px high, 16 px horizontal padding,
  8 px radius, 600 weight, optional 16 px icon. Hover `orange-hover`. Focus 2 px
  navy ring. Disabled 45% opacity, no pointer.
- Secondary: white background, 1 px `border-strong`, navy text. Hover
  `surface-alt`.
- Ghost: transparent, muted text, hover `surface-alt`.
- Danger: white background, 1 px `#FCA5A5`, `danger` text; confirm modal.
- Icon button: 40×40, 8 px radius, 18 px icon, tooltip + accessible label.
- Link action: navy 600, arrow 14 px; hover underline.

### Inputs
- Label above: 12/16 600 navy; required `*` in danger.
- Field 40 px, white, 1 px `border-strong`, 8 px radius, 12 px padding.
- Placeholder `muted-light`; never use placeholder as the only label.
- Focus: keep the 1 px `border-strong` border + 2 px navy `focus` ring
  (offset 0).
- Error: border danger + 11/16 danger message below; preserve the value.
- Helper: 11/16 muted below.
- Money: right aligned, thousands separated, FCFA suffix inside the field or in
  the label. Date: `dd/MM/yyyy`, calendar icon on the right.
- Select: same shell, chevron 16 px; menu white, radius 10, shadow, 36 px items.
- Search: magnifier 16 px, 40 px, clear button when filled.

### Badges & tags
- Badge: 22 px high, 8 px radius, 10/14 700 uppercase, 8 px horizontal.
  - success: `success-bg` / `success`
  - warning: `warning-bg` / `warning`
  - danger: `danger-bg` / `danger`
  - neutral: `#F1F5F9` / `muted`
  - info: `info-bg` / `info`
- Tag: pill, 24 px, 12/16, border, optional remove icon.

### KPI card
- Surface card, 12 px radius, 24 px padding, min height 120 px.
- Label 10/14 700 uppercase muted; value 32/40 700 navy; unit 12/16 muted;
  hint 12/16 muted with optional delta (green/red).
- One accent variant: `#FFF8EF` background with orange left border 3 px (net).
- Never put more than 4 KPI cards in one row at 1440.

### Alert row
- Icon circle 32 px (warning/danger/info tint), title 13/18 600, subtitle 12/16
  muted, chevron right.
- Entire row clickable; hover `surface-alt`; focus ring.
- Severity icon: `!` warning, `×` danger, `i` info.

### Data table
- Card surface, 12 px radius, header `surface-alt`, 44 px.
- Header 10/14 700 uppercase muted, 0.08em; rows 48 px; 1 px `border` between
  rows; hover `#F8FAFC`; selected `orange-soft`.
- First column: human-readable identifier (name + matricule below), not an ID.
- Money right aligned; status badge; row action "Voir →" or overflow menu.
- Sticky header; visible active filters; result count "42 employés".
- Empty state replaces the table, not just a blank body.
- Loading: 6 skeleton rows; no spinner in the table body.
- Batch selection: checkbox column, batch bar appears above the table.

### Modal
- Scrim `rgba(11,36,71,.45)`, centered card 560 px, radius 16, padding 32.
- Title 20/28 700; body 14/20; actions right aligned, primary last.
- Close `×` 40×40 top right. Esc closes. Click outside closes only for
  non-destructive modals. Focus trap; return focus to the trigger.
- Destructive confirm: title names the object and consequence; primary label is a
  verb ("Valider la paie de novembre"), no default focus on the destructive
  action. For the most dangerous action, require typing "VALIDER".

### Drawer
- Right side, 480 px, surface, full height, shadow, 24 px padding.
- Used for employee dossier and element details. Keeps the table visible.
- Header with title + close; sticky footer with save/cancel.

### Stepper
- Horizontal 3 steps: number circle 32 px, title 14/20 600, subtitle 12/16 muted.
- Current: orange circle, navy number; completed: navy circle with check;
  future: `surface-alt` circle, muted.
- Connector 1 px `border`.
- Steps are clickable only if the current state allows it; otherwise tooltip.

### Banner / toast
- Banner: full width inside content, 12 px radius, 14/20, icon 18 px, optional
  action. Success/warning/danger/info tints.
- Toast: bottom right, 360 px, surface, shadow, 4 s, close; success after save.

### Empty / loading / error
- Empty: icon 40 px in a 64 px tinted circle, title 16/24 600, body 14/20 muted,
  primary action. Left aligned block; centered in large cards.
- No results: "Aucun employé ne correspond à ces filtres." + "Réinitialiser".
- Loading: skeleton rows/cards, never a full-page spinner for tables.
- Error: plain language, what happened, what to do, "Réessayer".
- Permission: lock icon, "Accès réservé aux administrateurs."

### Charts
- Bars 24 px wide, 8 px radius top, `chart-1`; current month `chart-2`.
- Gridlines 1 px `border`, labels 11/16 muted; value label above the current bar.
- No 3D, no gradients, no legends when one series.
- Always include a text summary for screen readers.

### Progress
- Calculation: stepper + progress bar 6 px + "Étape 2 sur 3 — Calcul des
  bulletins" + cancel. Allow background execution; success dialog summarizes.

## 7. Screen patterns

### 7.1 Connexion (1440×1024)
Navy full-bleed background `#0B2447`. Centered white card 520 px, radius 16,
padding 40. Brand mark 56 px orange square, "PAIE 237" 28/36 700, subtitle
"Connectez-vous à votre espace de gestion." Fields Identifiant, Mot de passe
(with show/hide), button "Se connecter →" full width, error area above the
button. No profile selector. Small footer "Vos données de paie restent
confidentielles." Bottom-left "La paie, en toute sérénité." bottom-right
"Conçu pour les PME du Cameroun."

### 7.2 Tableau de bord
- Header: eyebrow "VOTRE ESPACE DE TRAVAIL", title "Bonjour Marie,",
  subtitle "Voici l'essentiel de votre paie de novembre.", primary "Calculer la
  paie →".
- 4 KPI cards: Employés 42 (39 actifs · 3 en congé), Masse salariale brute
  18 450 000 FCFA (+4,2 % sur octobre), Total des retenues 3 120 000 FCFA,
  Net à payer 15 330 000 FCFA (accent).
- Row 2: chart card 2/3 "Évolution de la masse salariale" (6 months, bars,
  +4,2 % badge, values in millions FCFA); alerts card 1/3 "Alertes récentes"
  (3 rows) + "Tout voir".
- Row 3: "Votre cycle de paie" card: Novembre 2026 + 3 steps (Saisir les
  éléments, Calculer les salaires, Éditer les fiches) with "Ouvrir →".
- Footer: "Dernière mise à jour : aujourd'hui à 09:42" + "Données de
  démonstration · FCFA (XAF)".

### 7.3 Employés
- Title "Vos employés", subtitle, primary "+ Ajouter un employé".
- Toolbar: search 320 px, Service select, Statut select, count right.
- Table columns: Employé (name + matricule), Service, Contrat, Brut (FCFA),
  Statut (badge), Action ("Voir →"). 48 px rows. 42 rows.
- Footer: "42 dossiers · Faites défiler la liste pour voir tous les employés"
  + density toggle.
- Row click opens the dossier drawer.

### 7.4 Dossier employé (drawer 480 px)
- Header "Dossier employé" + close; subtitle "Informations contractuelles et
  coordonnées de paie."
- Sections: Informations personnelles (nom, matricule, email, téléphone, date de
  naissance, enfants), Contrat et rémunération (service, type, salaire de base,
  date d'entrée, date de fin, poste), Coordonnées de paie (CNPS, numéro
  contribuable, banque/RIB — read-only if not implemented), Fiche de paie du mois
  (brut, net, "Voir la fiche →").
- Sticky footer: "Enregistrer les modifications" + "Annuler"; dirty-state guard.
- Explicit separation: salaire de base contractuel is editable; brut du mois is
  computed and read-only.

### 7.5 Éléments de paie
- Title "Éléments de paie", subtitle, primary "Enregistrer la saisie".
- Info banner: "Période ouverte : 1 – 30 novembre 2026. Montants en FCFA,
  absences en jours."
- Card "Variables mensuelles" with "+ Ajouter un élément".
- Editable table: Employé (name + matricule), Primes (FCFA), Heures sup. (FCFA),
  Absences (j), Avances (FCFA), Action (Modifier). 48 px rows; inline inputs
  40 px; one editing model; dirty indicator per row; global save.
- Footer totals: Total des primes 130 000 FCFA; Heures supplémentaires 30 000;
  Avances 45 000; "Passer au calcul →".
- Filter/search across all 42 employees; "5 employés avec des éléments
  variables · 37 sans modification".

### 7.6 Calcul de la paie
- Title "Préparez votre paie de novembre", subtitle, status badge "À calculer".
- Stepper 3 steps: Préparation (active), Calcul, Validation.
- Card "Contrôles avant calcul": checklist rows with check/warning icons:
  42 employés à traiter; éléments variables saisis; paramètres disponibles;
  3 alertes à contrôler + "Consulter les alertes →".
- Right navy card "La paie du mois": 42 employés éligibles; devise FCFA (XAF);
  primary "Lancer le calcul →"; blockers listed above the button.
- Warning banner: "Un calcul indicatif, à contrôler avant validation."
- Result state: title "Le calcul de la paie est terminé"; success banner;
  3 KPIs (brut, retenues, net); "Répartition des montants" bars; "Et maintenant ?"
  3 steps; "Recalculer", "Consulter les alertes", "Valider la paie".

### 7.7 État des paies
- Title "État des paies", subtitle, "Exporter ⌄" + status chip + "Valider".
- Card: "NOVEMBRE 2026 · 42 employés · FCFA (XAF)".
- Table: Employé, Service, Brut, Retenues, Net à payer, Fiche ("Voir →").
- Variance: a second view/toggle "Variance" comparing to October; sort by
  absolute change; explain "Prime ajoutée", "2 jours d'absence", "Nouvel
  employé"; mark reviewed.
- Totals bar navy: 42 employés; Brut total; Retenues; Net à payer; Coût
  employeur.
- Validation modal (receipt): brut, net, coût employeur, effectif, date de
  paiement, cutoff, variances non revues; primary "Valider la paie de
  novembre". Admin only. After validation: read-only state, "Éditer les fiches".

### 7.8 Fiches de paie
- Title "Fiches de paie", subtitle, primary "Éditer les 42 fiches".
- Master-detail: left list 320 px (name, matricule, period, chevron), right
  bulletin preview.
- Bulletin: header PAIE 237 + company + "BULLETIN DE PAIE" + period; employee
  name, matricule, poste, service; lines with base/gains/retenues:
  Salaire de base, Primes et indemnités, Heures supplémentaires, Déduction pour
  absences, CNPS (4,20 %), CFC (1,00 %), IRPP, CAC, Avances; NET À PAYER;
  brut/retenues/paiement; specimen note.
- Actions "PDF" and "Imprimer"; bulk edition modal with count and progress.

### 7.9 Paramètres
- Title "Paramètres de l'entreprise", subtitle, "Enregistrer".
- Two columns: Informations de l'entreprise (raison sociale, ville, pays,
  devise); Accès et profils (user, role, permissions).
- "Paramètres de paie": périodicité, date de paiement, version du référentiel,
  date d'effet; rates **read-only** with a link "Gérer les barèmes (E4.2)".
- "Sécurité": only real features; no fake checkmarks.

### 7.10 Modales et états
- Période de paie (only November 2026, other months disabled).
- Alertes (3 items with actions).
- Export (PDF/Excel, simulated notice if not implemented).
- Ajouter un employé (nom, service, contrat, salaire, date d'entrée, email).
- Modifier un élément (prime, HS, absences, avance, commentaire).
- Confirmation de calcul, confirmation de validation, succès, erreur.
- Empty states, skeletons, permission denied, no results.

## 8. UX rules (numbered)

- UX-01 Blockers before the primary action; each names the person, problem, fix.
- UX-02 Irreversible actions name their consequence.
- UX-03 Approval is a receipt: gross, net, employer cost, headcount, pay date,
  debit date, cutoff, flagged variances.
- UX-04 Variance vs previous period is ranked, explained, markable reviewed.
- UX-05 Tables: human first column, sticky header, visible filters, count,
  48 px rows, right-aligned money.
- UX-06 One editing model per screen; no inline+modal duplication.
- UX-07 Long operations show progress and can run in background.
- UX-08 Empty, loading, error and permission states are designed.
- UX-09 Full keyboard path; focus 2 px / 3:1; Esc closes layers.
- UX-10 WCAG 2.2 AA: 4.5:1 text, 3:1 UI, 24×24 targets, labels.
- UX-11 fr-CM amounts/dates: FCFA, narrow no-break space, dd/MM/yyyy.
- UX-12 No fake data or affordance; no hardcoded totals.
- UX-13 Role/session visible; sensitive actions audited; no login role selector.
- UX-14 1440×1024 reference, 1280×800 usable, 125–200 % scaling.
- UX-15 Tokens single source; components documented with states.
- UX-16 Plain-language, actionable errors; preserve input.
- UX-17 Search/filter on every list; count; reset.
- UX-18 Period status always visible; editing locked after calculation/validation.
- UX-19 Reopen/correction explicit, audited, previewed.
- UX-20 Contextual help; no mandatory manual.

## 9. Accessibility

- WCAG 2.2 AA: 1.4.3, 1.4.11, 2.1.1, 2.4.3, 2.4.7, 2.5.8, 3.3.1, 3.3.3.
- Focus ring 2 px, 3:1 change, never removed; visible on navy, white and orange.
- Keyboard: Tab/Shift+Tab, Enter/Space, Esc, arrows, Ctrl+S save, Ctrl+Enter
  calculate, F5 refresh.
- Labels associated; icon-only buttons have accessible names.
- Tables expose headers, row labels, sort state.
- Status uses text + color; charts have text summaries.
- Targets ≥ 24×24 (40×40 recommended); no hover-only actions.

## 10. Voice & content

- French, concise, professional. "Vous" for the user.
- Verbs for actions: "Calculer la paie", "Valider la paie de novembre",
  "Enregistrer la saisie", "Réessayer".
- Name the object and consequence: "Les 42 bulletins seront générés.
  La validation clôture la période."
- No technical jargon (no "payload", "endpoint", "null").
- Empty states guide the next action; errors explain what to do.
- Demo data is labeled "Données de démonstration" once, not on every row.

## 11. Anti-patterns

- No editable-looking read-only fields; use plain text or a disabled state with a
  reason.
- No login profile selector; the role comes from the account.
- No "Valider" with blocking alerts; no "Oui/Non" confirmations; label the
  consequence.
- No modal for deep editing when a drawer/table would preserve context.
- No 59 px rows for a 42-row table; 48 px default.
- No hardcoded FCFA totals; no fake SMIG/RIB alerts.
- No white text on orange; no low-contrast gray on gray.
- No decorative icons next to every KPI; the number is the signal.
- No full-screen dossier that drops the shell and period selector.

## 12. OpenDesign brief

Create a high-fidelity, clickable HTML prototype of all screens below, at
1440×1024, with a 1280×800 responsive fallback.

Deliverables:
- `index.html`: screen switcher (Connexion, Tableau de bord, Employés, Dossier,
  Éléments, Calcul, État, Fiches, Paramètres).
- `styles.css`: tokens from this document, no external CDN.
- `app.js`: screen navigation, modal open/close, state toggles (empty, loading,
  error, validation success), keyboard Esc.
- A "States" panel to switch: default, empty, loading, error, modal, success.
- Reference images are in `reference/`; match layout, palette, typography and
  density. Do not copy fake totals from the images; use the data below.
- Use the exact French copy from this document.
- No production payroll logic; this is a design reference.

Demo data (display only):
- Company: Les Ateliers du Wouri, Douala, Cameroun.
- User: Marie Njoya, Comptable.
- Period: Novembre 2026, 42 employés.
- Employees: Paul Nkou, Alice Abena, Brice Tchoumi, Carole Mballa, Daniel Fotso,
  Estelle Ngo, Jean Mbarga, Sylvie Atangana, André Kamga, Béatrice Ewondo,
  Christian Etoa, Diane Mvondo.
- Amounts: use the patterns above, not invented net totals.

Quality bar:
- The dashboard must read in 5 seconds: period, 4 KPIs, one chart, alerts,
  next action.
- The calculation screen must show blockers before "Lancer le calcul".
- The validation modal must look like a receipt.
- Every table must have a designed empty state.
- Every focus state must be visible.
