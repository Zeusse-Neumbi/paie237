(() => {
  'use strict';

  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));

  const numberFormat = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 });
  const money = (value) => numberFormat.format(Math.round(Number(value) || 0)).replace(/\u00A0/g, '\u202F');
  const parseMoney = (value) => Number(String(value ?? '').replace(/[^\d]/g, '')) || 0;
  const normalize = (value) =>
    String(value ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();

  const esc = (value) =>
    String(value ?? '').replace(/[&<>"']/g, (char) => {
      const map = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
      return map[char];
    });

  const initials = (name) =>
    name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase();

  const icon = (symbol, className = 'icon') =>
    `<svg class="${className}" aria-hidden="true"><use href="#${symbol}"></use></svg>`;

  /* ------------------------------------------------------------------------ */
  /* Demo data                                                                */
  /* ------------------------------------------------------------------------ */

  const BASE_EMPLOYEES = [
    {
      name: 'Paul Nkou', poste: 'Assistant administratif', service: 'Administration', contract: 'CDI',
      gross: 450000, net: 374000, status: 'Actif', entry: '02/01/2024', end: '',
      email: 'paul.nkou@atelierswouri.cm', phone: '+237 6 99 12 34 56', birth: '12/03/1990', children: 2,
      bank: 'Afriland First Bank · RIB enregistré', cnps: 'CNPS-237-000184', contrib: 'M0412345678',
      prime: 25000, hs: 10000, abs: 0, advance: 0
    },
    {
      name: 'Alice Abena', poste: 'Chargée de clientèle', service: 'Commercial', contract: 'CDI',
      gross: 520000, net: 432000, status: 'Actif', entry: '15/03/2023', end: '',
      email: 'alice.abena@atelierswouri.cm', phone: '+237 6 77 45 21 08', birth: '24/08/1991', children: 1,
      bank: 'Non renseigné', cnps: 'CNPS-237-000231', contrib: 'M0412389210',
      prime: 40000, hs: 0, abs: 0, advance: 30000
    },
    {
      name: 'Brice Tchoumi', poste: 'Agent logistique', service: 'Logistique', contract: 'CDD',
      gross: 380000, net: 316000, status: 'Actif', entry: '01/09/2025', end: '13/12/2026',
      email: 'brice.tchoumi@atelierswouri.cm', phone: '+237 6 55 03 76 41', birth: '09/01/1994', children: 0,
      bank: 'SGC · RIB enregistré', cnps: 'CNPS-237-000302', contrib: 'M0412457812',
      prime: 15000, hs: 20000, abs: 1, advance: 0
    },
    {
      name: 'Carole Mballa', poste: 'Responsable finance', service: 'Finance', contract: 'CDI',
      gross: 600000, net: 498000, status: 'Actif', entry: '10/01/2022', end: '',
      email: 'carole.mballa@atelierswouri.cm', phone: '+237 6 90 18 44 32', birth: '16/11/1987', children: 3,
      bank: 'BICEC · RIB enregistré', cnps: 'CNPS-237-000087', contrib: 'M0412201456',
      prime: 50000, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Daniel Fotso', poste: 'Opérateur de production', service: 'Production', contract: 'CDI',
      gross: 320000, net: 266000, status: 'En congé', entry: '05/06/2021', end: '',
      email: 'daniel.fotso@atelierswouri.cm', phone: '+237 6 71 09 12 65', birth: '03/05/1993', children: 2,
      bank: 'Afriland First Bank · RIB enregistré', cnps: 'CNPS-237-000245', contrib: 'M0412567203',
      prime: 0, hs: 0, abs: 2, advance: 15000
    },
    {
      name: 'Estelle Ngo', poste: 'Assistante commerciale', service: 'Commercial', contract: 'CDI',
      gross: 290000, net: 241000, status: 'Actif', entry: '12/09/2024', end: '',
      email: 'estelle.ngo@atelierswouri.cm', phone: '+237 6 74 88 20 19', birth: '19/02/1996', children: 0,
      bank: 'SGC · RIB enregistré', cnps: 'CNPS-237-000311', contrib: 'M0412612398',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Jean Mbarga', poste: "Agent d'entretien", service: 'Administration', contract: 'CDD',
      gross: 35000, net: 34000, status: 'À vérifier', entry: '03/02/2025', end: '28/02/2027',
      email: 'jean.mbarga@atelierswouri.cm', phone: '+237 6 78 33 51 42', birth: '22/07/1985', children: 4,
      bank: 'Afriland First Bank · RIB enregistré', cnps: 'CNPS-237-000345', contrib: 'M0412668741',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Sylvie Atangana', poste: 'Assistante RH', service: 'Administration', contract: 'CDI',
      gross: 450000, net: 374000, status: 'En congé', entry: '18/07/2020', end: '',
      email: 'sylvie.atangana@atelierswouri.cm', phone: '+237 6 96 22 09 77', birth: '11/10/1988', children: 2,
      bank: 'BICEC · RIB enregistré', cnps: 'CNPS-237-000094', contrib: 'M0412234561',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'André Kamga', poste: "Chef d'équipe", service: 'Production', contract: 'CDI',
      gross: 410000, net: 340000, status: 'Actif', entry: '06/04/2019', end: '',
      email: 'andre.kamga@atelierswouri.cm', phone: '+237 6 52 47 31 86', birth: '07/06/1982', children: 3,
      bank: 'Afriland First Bank · RIB enregistré', cnps: 'CNPS-237-000068', contrib: 'M0412198774',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Béatrice Ewondo', poste: 'Comptable', service: 'Finance', contract: 'CDI',
      gross: 360000, net: 298000, status: 'Actif', entry: '23/11/2022', end: '',
      email: 'beatrice.ewondo@atelierswouri.cm', phone: '+237 6 94 15 27 60', birth: '30/09/1990', children: 1,
      bank: 'BICEC · RIB enregistré', cnps: 'CNPS-237-000152', contrib: 'M0412360457',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Christian Etoa', poste: 'Chauffeur-livreur', service: 'Logistique', contract: 'CDD',
      gross: 480000, net: 399000, status: 'Actif', entry: '14/02/2023', end: '31/03/2027',
      email: 'christian.etoa@atelierswouri.cm', phone: '+237 6 75 62 11 04', birth: '05/12/1986', children: 3,
      bank: 'SGC · RIB enregistré', cnps: 'CNPS-237-000198', contrib: 'M0412440023',
      prime: 0, hs: 0, abs: 0, advance: 0
    },
    {
      name: 'Diane Mvondo', poste: 'Contrôleuse qualité', service: 'Production', contract: 'CDI',
      gross: 330000, net: 273000, status: 'En congé', entry: '03/11/2026', end: '',
      email: 'diane.mvondo@atelierswouri.cm', phone: '+237 6 70 31 88 24', birth: '27/01/1997', children: 0,
      bank: 'Afriland First Bank · RIB enregistré', cnps: 'CNPS-237-000412', contrib: 'M0412703319',
      prime: 0, hs: 0, abs: 0, advance: 0
    }
  ];

  function buildEmployees() {
    return Array.from({ length: 42 }, (_, index) => {
      const base = BASE_EMPLOYEES[index % BASE_EMPLOYEES.length];
      const hasVariables = index < 5;
      const prime = hasVariables ? base.prime : 0;
      const hs = hasVariables ? base.hs : 0;
      return {
        ...base,
        id: `EMP-${String(index + 1).padStart(3, '0')}`,
        name: base.name,
        status: index < 12 ? base.status : 'Actif',
        hasVariables,
        prime,
        hs,
        abs: hasVariables ? base.abs : 0,
        advance: hasVariables ? base.advance : 0,
        baseSalary: base.gross - prime - hs
      };
    });
  }

  const employees = buildEmployees();

  const VARIANCES = [
    { id: 'EMP-001', october: 358000, reason: 'Prime ajoutée', tone: 'neutral' },
    { id: 'EMP-002', october: 400000, reason: 'Prime ajoutée', tone: 'neutral' },
    { id: 'EMP-003', october: 327500, reason: '1 jour d’absence', tone: 'warning' },
    { id: 'EMP-012', october: null, reason: 'Nouvel employé', tone: 'info' }
  ];

  const DEFAULT_REVIEWS = ['EMP-001', 'EMP-002'];
  const LIST_STATES = ['default', 'empty', 'loading', 'error'];
  const LIST_ROUTES = ['employes', 'dossier', 'elements-de-paie', 'etat-des-paies', 'fiches-de-paie'];

  const state = {
    route: 'connexion',
    listState: 'default',
    stateButton: 'default',
    calcView: 'ready',
    validated: false,
    activeModal: null,
    activeModalName: null,
    drawerOpen: false,
    drawerDirty: false,
    discardArmed: false,
    currentEmployeeId: 'EMP-001',
    selectedEmployeeId: 'EMP-001',
    etatTab: 'bulletins',
    reviews: new Set(DEFAULT_REVIEWS),
    density: 'compact',
    employeeSearch: '',
    employeeService: '',
    employeeStatus: '',
    elementsSearch: '',
    etatSearch: '',
    fichesSearch: '',
    dirtyElements: new Set(),
    pendingAfterRoute: null,
    lastFocused: null,
    drawerReturnFocus: null,
    exportScope: 'etat',
    calcTimer: null,
    bulkTimer: null,
    bulkRunning: false,
    toastTimer: null,
    discardTimer: null
  };

  const getEmployee = (id) => employees.find((employee) => employee.id === id);
  const retention = (employee) => Math.max(0, employee.gross - employee.net);

  function statusBadge(status) {
    const badgeClass =
      status === 'Actif' ? 'badge-success' :
      status === 'En congé' ? 'badge-info' :
      status === 'À vérifier' ? 'badge-warning' : 'badge-neutral';
    return `<span class="badge ${badgeClass}"><span class="status-dot" aria-hidden="true"></span>${esc(status)}</span>`;
  }

  /* ------------------------------------------------------------------------ */
  /* Global helpers                                                           */
  /* ------------------------------------------------------------------------ */

  const appShell = $('#app-shell');
  const loginScreen = $('#screen-connexion');
  const main = $('#main');
  const topbarTitle = $('#topbar-title');
  const statesPanel = $('#states-panel');
  const drawerLayer = $('#drawer-layer');
  const userMenu = $('#user-menu');
  const userMenuButton = $('#user-menu-button');
  const toastRegion = $('#toast-region');

  const ROUTES = {
    connexion: 'Connexion',
    'tableau-de-bord': 'Tableau de bord',
    employes: 'Employés',
    dossier: 'Dossier employé',
    'elements-de-paie': 'Éléments de paie',
    'calcul-de-la-paie': 'Calcul de la paie',
    'etat-des-paies': 'État des paies',
    'fiches-de-paie': 'Fiches de paie',
    parametres: 'Paramètres'
  };

  function dismissToast() {
    clearTimeout(state.toastTimer);
    state.toastTimer = null;
    toastRegion.replaceChildren();
    document.body.classList.remove('has-toast');
  }

  function showToast(title, text = '', type = 'success') {
    clearTimeout(state.toastTimer);
    const toast = document.createElement('div');
    toast.className = `toast${type === 'error' ? ' is-error' : ''}`;
    toast.setAttribute('role', 'status');
    toast.innerHTML = `
      <span class="toast-icon">${icon(type === 'error' ? 'i-alert-triangle' : 'i-check')}</span>
      <div class="toast-content"><p class="toast-title"></p><p class="toast-text"></p></div>
      <button class="toast-close" type="button" aria-label="Fermer la notification">${icon('i-x', 'icon icon-sm')}</button>
    `;
    $('.toast-title', toast).textContent = title;
    $('.toast-text', toast).textContent = text;
    toastRegion.replaceChildren(toast);
    document.body.classList.add('has-toast');
    $('.toast-close', toast).addEventListener('click', dismissToast);
    state.toastTimer = setTimeout(dismissToast, 4200);
  }

  function getFocusable(container) {
    return $$(
      'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
      container
    ).filter((element) => {
      if (element.closest('[hidden]')) return false;
      if (element.getAttribute('aria-hidden') === 'true') return false;
      return Boolean(element.offsetWidth || element.offsetHeight || element.getClientRects().length);
    });
  }

  function updateBodyLayers() {
    const modalOpen = Boolean(state.activeModal);
    document.body.classList.toggle('modal-open', modalOpen);
    document.body.classList.toggle('drawer-open', state.drawerOpen);
    document.body.classList.toggle('no-scroll', modalOpen || state.drawerOpen);
  }

  function closeUserMenu() {
    if (!userMenu || userMenu.hidden) return;
    userMenu.hidden = true;
    userMenuButton?.setAttribute('aria-expanded', 'false');
  }

  /* ------------------------------------------------------------------------ */
  /* Topbar / routing                                                         */
  /* ------------------------------------------------------------------------ */

  function updateTopbarStatus() {
    const indicator = $('#period-status');
    const label = $('#period-status-text');
    if (!indicator || !label) return;
    let text = 'À calculer';
    let tone = 'is-warning';
    if (state.validated) {
      text = 'Validée';
      tone = 'is-success';
    } else if (state.calcView === 'result') {
      text = 'Calculée';
      tone = 'is-success';
    } else if (state.calcView === 'running') {
      text = 'En calcul';
      tone = 'is-info';
    }
    indicator.className = `period-status ${tone}`;
    label.textContent = text;
    $('.period-btn')?.setAttribute('aria-label', `Période de paie : novembre 2026, ${text.toLowerCase()}`);
  }

  const routeFromHash = () => {
    const raw = location.hash.replace(/^#\/?/, '').split('?')[0];
    if (!raw) return 'connexion';
    return ROUTES[raw] ? raw : 'tableau-de-bord';
  };

  function navigate(route, after) {
    const target = `#/${route}`;
    if (location.hash === target) {
      renderRoute();
      after?.();
      return;
    }
    state.pendingAfterRoute = after || null;
    location.hash = target;
  }

  function renderRoute() {
    const previous = state.route;
    const route = routeFromHash();
    if (previous !== route && state.activeModal) closeAllModals({ restoreFocus: false });
    state.route = route;
    closeUserMenu();

    const isLogin = route === 'connexion';
    document.body.classList.toggle('is-login', isLogin);
    loginScreen.hidden = !isLogin;
    appShell.hidden = isLogin;

    if (isLogin) {
      closeAllModals({ restoreFocus: false });
      closeDrawer({ force: true, restoreFocus: false });
      document.title = 'PAIE 237 · Connexion';
      const pending = state.pendingAfterRoute;
      state.pendingAfterRoute = null;
      pending?.();
      return;
    }

    const screenKey = route === 'dossier' ? 'employes' : route;
    $$('.screen').forEach((screen) => {
      screen.hidden = screen.dataset.screen !== screenKey;
    });

    topbarTitle.textContent = ROUTES[route] || 'PAIE 237';
    document.title = `PAIE 237 · ${ROUTES[route] || 'Tableau de bord'}`;

    const navRoute = route === 'dossier' ? 'employes' : route;
    $$('[data-nav]').forEach((link) => {
      const active = link.dataset.nav === navRoute;
      link.classList.toggle('is-active', active);
      if (active) link.setAttribute('aria-current', 'page');
      else link.removeAttribute('aria-current');
    });

    if (route !== 'dossier' && state.drawerOpen) closeDrawer({ force: true, restoreFocus: false });

    renderCalc();
    renderValidationState();
    updateTopbarStatus();
    applyListState();

    if (route === 'dossier') {
      const employee = getEmployee(state.currentEmployeeId) || employees[0];
      openDrawer(employee, true);
    } else {
      requestAnimationFrame(() => main.focus({ preventScroll: true }));
    }

    window.scrollTo(0, 0);
    const pending = state.pendingAfterRoute;
    state.pendingAfterRoute = null;
    pending?.();
  }

  window.addEventListener('hashchange', renderRoute);

  /* ------------------------------------------------------------------------ */
  /* Modals                                                                   */
  /* ------------------------------------------------------------------------ */

  function prepareReceipt() {
    const validated = state.validated;
    const unreviewed = VARIANCES.filter((item) => !state.reviews.has(item.id)).length;
    $('#validation-title').textContent = validated ? 'Reçu de validation' : 'Valider la paie de novembre ?';
    $('#validation-desc').textContent = validated
      ? 'La période a été clôturée. Ce reçu est conservé dans le journal d’audit.'
      : 'La validation clôture la période et rend les bulletins en lecture seule.';
    $('#receipt-stamp').hidden = !validated;
    $('#receipt-warning').hidden = validated;
    $('#receipt-cancel').hidden = validated;
    $('#confirm-validation').hidden = validated;
    $('#receipt-close').hidden = !validated;
    $('#receipt-variances').innerHTML = `${unreviewed}${unreviewed ? ' <button class="link-action receipt-variance-link" type="button" id="receipt-variance-link">Examiner</button>' : ''}`;
    $('#receipt-footnote').textContent = validated
      ? 'Validation le 30/11/2026 à 10:18 · Marie Njoya, Comptable · Journal d’audit activé'
      : 'En attente de validation · préparé le 30/11/2026 à 10:18 · Marie Njoya, Comptable';
  }

  function resetBulkModal() {
    clearInterval(state.bulkTimer);
    state.bulkTimer = null;
    state.bulkRunning = false;
    const modal = $('[data-modal="fiches"]');
    if (!modal) return;
    $$('[data-close-modal]', modal).forEach((button) => { button.disabled = false; });
    $('#bulk-progress').hidden = true;
    $('#bulk-note').hidden = false;
    $('#confirm-bulk').hidden = false;
    $('#bulk-progress-fill').style.width = '0%';
    $('#bulk-progress-value').textContent = '0 %';
    $('#bulk-progress-label').textContent = 'Génération des fiches…';
    $('.bulk-progress .progress')?.setAttribute('aria-valuenow', '0');
  }

  function prepareExport() {
    const scope = state.exportScope === 'fiche' ? 'fiche' : 'etat';
    $('#export-title').textContent = scope === 'fiche' ? 'Exporter la fiche de paie' : 'Exporter';
    $$('#export-scope option').forEach((option) => {
      option.selected = option.value === scope;
    });
  }

  function prepareModal(name) {
    if (name === 'periode') {
      $$('.period-option').forEach((option) => {
        const radio = $('input', option);
        option.classList.toggle('is-selected', radio.checked && !radio.disabled);
      });
    }
    if (name === 'validation') prepareReceipt();
    if (name === 'export') prepareExport();
    if (name === 'fiches') resetBulkModal();
    if (name === 'employe') {
      $$('#employee-form [aria-invalid]').forEach((input) => input.removeAttribute('aria-invalid'));
      ['new-name-error', 'new-salary-error', 'new-entry-error'].forEach((id) => { $(`#${id}`).hidden = true; });
    }
  }

  function openModal(name, trigger = null) {
    const overlay = $(`[data-modal="${name}"]`);
    if (!overlay) return;
    closeUserMenu();
    dismissToast();
    if (state.activeModal) state.activeModal.hidden = true;
    state.lastFocused = trigger || document.activeElement;
    prepareModal(name);
    overlay.hidden = false;
    state.activeModal = overlay;
    state.activeModalName = name;
    updateBodyLayers();

    requestAnimationFrame(() => {
      const focusable = getFocusable(overlay);
      const auto = $('[data-autofocus]', overlay);
      const field = $('.modal-body input:not([type="hidden"]):not([disabled]), .modal-body select:not([disabled]), .modal-body textarea:not([disabled])', overlay);
      const primary = $('.modal .btn-primary', overlay);
      const preferred = [auto, field, primary].find((el) => el && focusable.includes(el)) || focusable[0];
      preferred?.focus({ preventScroll: true });
    });
  }

  function closeModal({ restoreFocus = true } = {}) {
    if (state.activeModalName === 'fiches' && state.bulkRunning) return;
    if (!state.activeModal) return;
    const previous = state.activeModal;
    previous.hidden = true;
    state.activeModal = null;
    state.activeModalName = null;
    updateBodyLayers();
    if (restoreFocus && state.lastFocused && document.contains(state.lastFocused)) {
      state.lastFocused.focus({ preventScroll: true });
    }
  }

  function closeAllModals(options = { restoreFocus: false }) {
    if (state.activeModal) {
      state.activeModal.hidden = true;
      state.activeModal = null;
      state.activeModalName = null;
    }
    updateBodyLayers();
    if (options.restoreFocus && state.lastFocused && document.contains(state.lastFocused)) {
      state.lastFocused.focus({ preventScroll: true });
    }
  }

  function showSuccess({ title, text, meta = '', primary = 'Fermer' }) {
    $('#success-title').textContent = title;
    $('#success-text').textContent = text;
    $('#success-meta').textContent = meta;
    $('#success-meta').hidden = !meta;
    $('#success-primary').textContent = primary;
    openModal('succes');
  }

  /* ------------------------------------------------------------------------ */
  /* Table states                                                             */
  /* ------------------------------------------------------------------------ */

  function updateEmployeesStateCount() {
    const count = $('#employees-count-toolbar');
    if (!count) return;
    if (state.listState === 'empty') count.textContent = '0 employé';
    else if (state.listState === 'loading') count.textContent = 'Chargement…';
    else if (state.listState === 'error') count.textContent = 'Indisponible';
  }

  function applyListState() {
    $$('.list-panel').forEach((panel) => {
      panel.hidden = panel.dataset.panel !== state.listState;
    });
    $$('.screen').forEach((screen) => {
      screen.setAttribute('aria-busy', String(state.listState === 'loading'));
    });
    if (state.listState !== 'default') updateEmployeesStateCount();
  }

  function setStateButton(name) {
    state.stateButton = name;
    $$('[data-demo-state]').forEach((button) => {
      const active = button.dataset.demoState === name;
      button.classList.toggle('is-active', active);
      button.setAttribute('aria-pressed', String(active));
    });
    const notes = {
      default: 'Liste : état par défaut.',
      empty: 'Liste : état vide.',
      loading: 'Liste : chargement en cours.',
      error: 'Liste : erreur de chargement.',
      'calc-result': 'Parcours : calcul terminé.',
      receipt: 'Parcours : reçu de validation.',
      success: 'Parcours : confirmation de succès.'
    };
    $('#states-note').textContent = notes[name] || notes.default;
  }

  /* ------------------------------------------------------------------------ */
  /* Employees                                                                */
  /* ------------------------------------------------------------------------ */

  function filterEmployees() {
    const query = normalize(state.employeeSearch);
    return employees.filter((employee) => {
      const haystack = normalize(`${employee.name} ${employee.id} ${employee.service} ${employee.poste}`);
      return (!query || haystack.includes(query)) &&
        (!state.employeeService || employee.service === state.employeeService) &&
        (!state.employeeStatus || employee.status === state.employeeStatus);
    });
  }

  function renderEmployees() {
    const rows = filterEmployees();
    const tbody = $('#employees-body');
    if (!tbody) return;

    if (!rows.length) {
      tbody.innerHTML = `<tr><td class="no-results-cell" colspan="6"><div class="no-results"><strong>Aucun employé ne correspond à ces filtres.</strong><span>Essayez un autre nom, un autre service ou un autre statut.</span><button class="btn btn-secondary btn-sm" type="button" data-reset-employees>Réinitialiser</button></div></td></tr>`;
    } else {
      tbody.innerHTML = rows.map((employee) => `
        <tr class="employee-row" data-employee="${employee.id}">
          <td><div class="person-cell"><span class="person-name">${esc(employee.name)}</span><span class="person-sub">${employee.id}</span></div></td>
          <td>${esc(employee.service)}</td>
          <td>${esc(employee.contract)}</td>
          <td class="cell-money">${money(employee.gross)}</td>
          <td>${statusBadge(employee.status)}</td>
          <td class="cell-action"><button class="row-link" type="button" data-open-employee="${employee.id}" aria-label="Ouvrir le dossier de ${esc(employee.name)}">Voir ${icon('i-arrow-right', 'icon icon-xs')}</button></td>
        </tr>`).join('');
    }

    const filtered = Boolean(state.employeeSearch || state.employeeService || state.employeeStatus);
    const count = $('#employees-count-toolbar');
    count.textContent = filtered ? `${rows.length} sur 42 employés` : '42 employés';
    if (state.listState !== 'default') updateEmployeesStateCount();

    $('#employees-table-meta').textContent = filtered
      ? `${rows.length} résultat${rows.length > 1 ? 's' : ''} sur 42 dossiers · Filtres actifs`
      : '42 dossiers · Faites défiler la liste pour voir tous les employés';
    $('#employee-search-clear').hidden = !state.employeeSearch;
    $('#employees-table').classList.toggle('is-comfortable', state.density === 'comfortable');
  }

  function resetEmployeeFilters() {
    state.employeeSearch = '';
    state.employeeService = '';
    state.employeeStatus = '';
    $('#employee-search').value = '';
    $('#employee-service').value = '';
    $('#employee-status').value = '';
    renderEmployees();
    $('#employee-search').focus();
  }

  /* ------------------------------------------------------------------------ */
  /* Éléments de paiement                                                     */
  /* ------------------------------------------------------------------------ */

  function variableCount() {
    return employees.filter((employee) => employee.hasVariables).length;
  }

  function updateElementTotals() {
    const variable = employees.filter((employee) => employee.hasVariables);
    $('#total-primes').textContent = money(variable.reduce((sum, employee) => sum + employee.prime, 0));
    $('#total-hs').textContent = money(variable.reduce((sum, employee) => sum + employee.hs, 0));
    $('#total-avances').textContent = money(variable.reduce((sum, employee) => sum + employee.advance, 0));
  }

  function updateElementSaveState() {
    const label = $('#elements-save-state');
    if (state.validated) {
      label.textContent = 'Période clôturée';
      label.classList.remove('is-dirty');
      return;
    }
    if (state.dirtyElements.size) {
      label.textContent = `${state.dirtyElements.size} ligne${state.dirtyElements.size > 1 ? 's' : ''} à enregistrer`;
      label.classList.add('is-dirty');
    } else {
      label.textContent = 'Saisie à jour';
      label.classList.remove('is-dirty');
    }
  }

  function syncElementsStatus() {
    const locked = state.validated;
    $('#elements-info').hidden = locked;
    $('#elements-locked').hidden = !locked;
    $('#save-elements').disabled = locked;
    $('#add-element').disabled = locked;
    $('#empty-add-element').disabled = locked;
    $('#elements-subtitle').textContent = locked
      ? 'Consultez les variables de novembre. La période est clôturée.'
      : 'Saisissez les variables de novembre avant de lancer le calcul.';
    const next = $('#elements-next');
    next.setAttribute('href', locked ? '#/etat-des-paies' : '#/calcul-de-la-paie');
    next.innerHTML = locked
      ? `Voir l’état des paies${icon('i-arrow-right', 'icon')}`
      : `Passer au calcul${icon('i-arrow-right', 'icon')}`;
    updateElementSaveState();
  }

  function renderElements() {
    const tbody = $('#elements-body');
    if (!tbody) return;
    const query = normalize(state.elementsSearch);
    const rows = employees.filter((employee) => !query || normalize(`${employee.name} ${employee.id}`).includes(query));
    const disabled = state.validated ? 'disabled' : '';

    if (!rows.length) {
      tbody.innerHTML = `<tr><td class="no-results-cell" colspan="6"><div class="no-results"><strong>Aucun employé ne correspond à cette recherche.</strong><span>Essayez un autre nom ou un autre matricule.</span><button class="btn btn-secondary btn-sm" type="button" data-reset-elements>Réinitialiser</button></div></td></tr>`;
    } else {
      tbody.innerHTML = rows.map((employee) => {
        const dirty = state.dirtyElements.has(employee.id);
        const fields = employee.hasVariables
          ? `
            <td class="cell-money"><input class="input" type="text" inputmode="numeric" value="${money(employee.prime)}" data-field="prime" data-id="${employee.id}" aria-label="Primes de ${esc(employee.name)}" ${disabled}></td>
            <td class="cell-money"><input class="input" type="text" inputmode="numeric" value="${money(employee.hs)}" data-field="hs" data-id="${employee.id}" aria-label="Heures supplémentaires de ${esc(employee.name)}" ${disabled}></td>
            <td class="cell-money"><input class="input" type="text" inputmode="numeric" value="${employee.abs}" data-field="abs" data-id="${employee.id}" aria-label="Absences en jours de ${esc(employee.name)}" ${disabled}></td>
            <td class="cell-money"><input class="input" type="text" inputmode="numeric" value="${money(employee.advance)}" data-field="advance" data-id="${employee.id}" aria-label="Avances de ${esc(employee.name)}" ${disabled}></td>`
          : `<td class="cell-money"><span class="row-empty">—</span></td><td class="cell-money"><span class="row-empty">—</span></td><td class="cell-money"><span class="row-empty">—</span></td><td class="cell-money"><span class="row-empty">—</span></td>`;
        const action = state.validated ? '<td></td>' : `<td><div class="cell-actions"><span class="dirty-flag" ${dirty ? '' : 'hidden'}><span class="status-dot" aria-hidden="true"></span>Modifié</span><button class="row-link" type="button" data-edit-element="${employee.id}" aria-label="${employee.hasVariables ? 'Modifier' : 'Ajouter'} les éléments de ${esc(employee.name)}">${employee.hasVariables ? 'Modifier' : 'Ajouter'}</button></div></td>`;
        return `<tr class="${dirty ? 'row-modified' : ''}" data-element-row="${employee.id}"><td><div class="person-cell"><span class="person-name">${esc(employee.name)}</span><span class="person-sub">${employee.id}</span></div></td>${fields}${action}</tr>`;
      }).join('');
    }

    const vars = variableCount();
    const summary = `${vars} employé${vars > 1 ? 's' : ''} avec des éléments variables · ${42 - vars} sans modification`;
    $('#elements-count').textContent = summary;
    $('#elements-meta').textContent = query ? `${rows.length} résultat${rows.length > 1 ? 's' : ''} sur 42 · ${summary}` : summary;
    $('#elements-search-clear').hidden = !state.elementsSearch;
    $('#elements-table').classList.toggle('is-readonly', state.validated);
    $('#elements-unsaved').hidden = true;
    syncElementsStatus();
    updateElementTotals();
  }

  function markElementDirty(id) {
    state.dirtyElements.add(id);
    const row = $(`[data-element-row="${id}"]`);
    if (row) {
      row.classList.add('row-modified');
      const flag = $('.dirty-flag', row);
      if (flag) flag.hidden = false;
    }
    updateElementSaveState();
    updateElementTotals();
  }

  function saveElements() {
    if (state.validated) return;
    if (!state.dirtyElements.size) {
      showToast('La saisie est déjà à jour', 'Aucune modification en attente pour novembre 2026.');
      return;
    }
    const count = state.dirtyElements.size;
    state.dirtyElements.clear();
    renderElements();
    showToast('Saisie enregistrée', `${count} ligne${count > 1 ? 's' : ''} variable${count > 1 ? 's' : ''} mise${count > 1 ? 's' : ''} à jour pour novembre 2026.`);
  }

  function openElementModal(id) {
    const employee = getEmployee(id);
    if (!employee || state.validated) return;
    $('#element-id').value = employee.id;
    $('#element-title').textContent = employee.hasVariables ? 'Modifier un élément' : 'Ajouter un élément';
    $('#element-employee').textContent = `${employee.name} · ${employee.id}`;
    $('#element-prime').value = money(employee.prime);
    $('#element-hs').value = money(employee.hs);
    $('#element-abs').value = employee.abs;
    $('#element-avance').value = money(employee.advance);
    $('#element-comment').value = employee.hasVariables ? 'Variables de novembre 2026' : '';
    $('#element-abs-error').hidden = true;
    $('#element-abs').removeAttribute('aria-invalid');
    openModal('element');
  }

  function addElement() {
    if (state.validated) return;
    const employee = employees.find((item) => !item.hasVariables) || employees[0];
    openElementModal(employee.id);
  }

  /* ------------------------------------------------------------------------ */
  /* État des paies / variance                                                */
  /* ------------------------------------------------------------------------ */

  function renderEtat() {
    const query = normalize(state.etatSearch);
    const rows = employees.filter((employee) => !query || normalize(`${employee.name} ${employee.id} ${employee.service}`).includes(query));
    const tbody = $('#etat-body');
    if (!tbody) return;

    if (!rows.length) {
      tbody.innerHTML = `<tr><td class="no-results-cell" colspan="6"><div class="no-results"><strong>Aucun employé ne correspond à cette recherche.</strong><span>Effacez la recherche pour retrouver les 42 employés.</span><button class="btn btn-secondary btn-sm" type="button" data-reset-etat>Réinitialiser</button></div></td></tr>`;
    } else {
      tbody.innerHTML = rows.map((employee) => `
        <tr>
          <td><div class="person-cell"><span class="person-name">${esc(employee.name)}</span><span class="person-sub">${employee.id}</span></div></td>
          <td>${esc(employee.service)}</td>
          <td class="cell-money">${money(employee.gross)}</td>
          <td class="cell-money">${money(retention(employee))}</td>
          <td class="cell-money"><strong>${money(employee.net)}</strong></td>
          <td class="cell-action"><button class="row-link" type="button" data-open-slip="${employee.id}" aria-label="Voir la fiche de ${esc(employee.name)}">Voir ${icon('i-arrow-right', 'icon icon-xs')}</button></td>
        </tr>`).join('');
    }

    $('#etat-meta').textContent = state.etatSearch
      ? `${rows.length} résultat${rows.length > 1 ? 's' : ''} sur 42 employés · Montants en FCFA`
      : "42 employés · Faites défiler pour consulter l’ensemble de l’état";
    $('#etat-search-clear').hidden = !state.etatSearch;
  }

  function renderVariance({ focusId = null } = {}) {
    const tbody = $('#variance-body');
    if (!tbody) return;
    const rows = VARIANCES.map((item) => {
      const employee = getEmployee(item.id);
      const november = employee?.net || 0;
      const diff = item.october === null ? november : november - item.october;
      const pct = item.october ? (diff / item.october) * 100 : null;
      return { ...item, employee, november, diff, pct };
    }).sort((a, b) => Math.abs(b.diff) - Math.abs(a.diff));

    tbody.innerHTML = rows.map((row) => {
      const reviewed = state.reviews.has(row.id);
      const badge = row.tone === 'warning' ? 'badge-warning' : row.tone === 'info' ? 'badge-info' : 'badge-neutral';
      const diffTone = row.diff > 0 ? 'variance-pos' : row.diff < 0 ? 'variance-neg' : 'variance-neutral';
      const diffText = `${row.diff > 0 ? '+' : row.diff < 0 ? '−' : ''}${money(Math.abs(row.diff))}`;
      const pctText = row.pct === null ? '—' : `${row.pct > 0 ? '+' : row.pct < 0 ? '−' : ''}${Math.abs(row.pct).toFixed(1).replace('.', ',')} %`;
      return `<tr>
        <td><div class="person-cell"><span class="person-name">${esc(row.employee.name)}</span><span class="person-sub">${row.id}</span></div></td>
        <td class="cell-money">${row.october === null ? '<span class="row-empty">—</span>' : money(row.october)}</td>
        <td class="cell-money">${money(row.november)}</td>
        <td class="cell-money"><span class="${diffTone}">${diffText}</span> <span class="variance-neutral">· ${pctText}</span></td>
        <td><span class="badge ${badge}">${esc(row.reason)}</span></td>
        <td class="review-cell"><label class="review-toggle ${reviewed ? 'is-reviewed' : ''}"><input type="checkbox" data-review="${row.id}" ${reviewed ? 'checked' : ''} aria-label="Marquer la variance de ${esc(row.employee.name)} comme revue"><span>${reviewed ? 'Revu' : 'À revoir'}</span></label></td>
      </tr>`;
    }).join('');

    const reviewed = rows.filter((row) => state.reviews.has(row.id)).length;
    const unreviewed = rows.length - reviewed;
    $('#variance-summary').textContent = `${rows.length} écarts · ${reviewed} revu${reviewed > 1 ? 's' : ''} · ${unreviewed} à revoir.`;
    $('#variance-meta').textContent = `${rows.length} écarts · ${reviewed} revu${reviewed > 1 ? 's' : ''} · ${unreviewed} à revoir`;
    $('#variance-count').textContent = String(unreviewed);
    $('#review-all').disabled = unreviewed === 0;
    $('#review-all').textContent = unreviewed === 0 ? 'Tous les écarts sont revus' : 'Tout marquer comme revu';
    if (focusId) requestAnimationFrame(() => $(`[data-review="${focusId}"]`)?.focus());
  }

  function switchEtatTab(tab) {
    state.etatTab = tab;
    const bulletins = tab === 'bulletins';
    $('#tab-bulletins').classList.toggle('is-active', bulletins);
    $('#tab-bulletins').setAttribute('aria-selected', String(bulletins));
    $('#tab-variance').classList.toggle('is-active', !bulletins);
    $('#tab-variance').setAttribute('aria-selected', String(!bulletins));
    $('#panel-bulletins').hidden = !bulletins;
    $('#panel-variance').hidden = bulletins;
    if (!bulletins) renderVariance();
  }

  function validatePayroll() {
    closeModal({ restoreFocus: false });
    state.validated = true;
    state.calcView = 'result';
    renderAll();
    showSuccess({
      title: 'La paie de novembre a été validée.',
      text: 'La période est clôturée. Les 42 bulletins sont disponibles en lecture seule et la validation est enregistrée dans le journal d’audit.',
      meta: 'Validée le 30/11/2026 à 10:18 · 42 bulletins · Net à payer 15\u202F330\u202F000 FCFA',
      primary: 'Voir l’état validé'
    });
  }

  function renderValidationState() {
    const validated = state.validated;
    const chip = $('#etat-status');
    chip.className = `badge badge-lg ${validated ? 'badge-success' : 'badge-warning'}`;
    chip.textContent = validated ? 'Validée' : 'Calculé';
    chip.setAttribute('aria-label', validated ? 'Statut : paie validée' : 'Statut : paie calculée');
    $('#validate-etat').hidden = validated;
    $('#receipt-etat').hidden = !validated;
    $('#edit-fiches').hidden = !validated;
    $('#validated-banner').hidden = !validated;
    $('#fiches-subtitle').textContent = validated
      ? 'Consultez et distribuez les bulletins validés de novembre.'
      : 'Consultez et éditez les bulletins individuels du mois.';
    $('#elements-info').hidden = validated;
    $('#elements-locked').hidden = !validated;
    $('#elements-subtitle').textContent = validated
      ? 'Consultez les variables de novembre. La période est clôturée.'
      : 'Saisissez les variables de novembre avant de lancer le calcul.';
    if (validated) {
      $('#elements-save-state').textContent = 'Période clôturée';
      $('#elements-save-state').classList.remove('is-dirty');
    }
  }

  /* ------------------------------------------------------------------------ */
  /* Fiches de paie                                                           */
  /* ------------------------------------------------------------------------ */

  function renderPayslipList() {
    const query = normalize(state.fichesSearch);
    const rows = employees.filter((employee) => !query || normalize(`${employee.name} ${employee.id}`).includes(query));
    const list = $('#payslip-list');
    if (!list) return;

    if (!rows.length) {
      list.innerHTML = `<div class="payslip-empty"><p>Aucun employé ne correspond à cette recherche.</p><button class="link-action" type="button" data-reset-fiches>Réinitialiser</button></div>`;
    } else {
      list.innerHTML = rows.map((employee) => {
        const selected = employee.id === state.selectedEmployeeId;
        return `<button class="payslip-item ${selected ? 'is-selected' : ''}" type="button" role="option" aria-selected="${selected}" data-slip="${employee.id}"><span class="payslip-copy"><span class="payslip-name">${esc(employee.name)}</span><span class="payslip-meta">${employee.id} · Novembre 2026</span></span>${icon('i-arrow-right', 'icon icon-sm')}</button>`;
      }).join('');
    }
    $('#fiches-count').textContent = query
      ? `${rows.length} résultat${rows.length > 1 ? 's' : ''} sur 42 fiches`
      : '42 fiches · Faites défiler la liste ↓';
    $('#fiches-search-clear').hidden = !state.fichesSearch;
  }

  function renderSlip() {
    const employee = getEmployee(state.selectedEmployeeId) || employees[0];
    state.selectedEmployeeId = employee.id;
    const base = Math.max(0, employee.gross - employee.prime - employee.hs);
    const absence = Math.round((base / 30) * employee.abs);
    const totalRetention = retention(employee);
    const cnpsTarget = Math.round(employee.gross * 0.042);
    const cfcTarget = Math.round(employee.gross * 0.01);
    let remaining = Math.max(0, totalRetention - absence - employee.advance);
    const cnps = Math.min(cnpsTarget, remaining);
    remaining -= cnps;
    const cfc = Math.min(cfcTarget, remaining);
    remaining -= cfc;
    const cac = Math.round(remaining / 11);
    const irpp = Math.max(0, remaining - cac);

    const lines = [
      ['Salaire de base', base, null],
      ['Primes et indemnités', employee.prime, null],
      ['Heures supplémentaires', employee.hs, null],
      ['Déduction pour absences', null, absence],
      ['CNPS (4,20 %)', null, cnps],
      ['CFC (1,00 %)', null, cfc],
      ['IRPP', null, irpp],
      ['CAC', null, cac],
      ['Avances sur salaire', null, employee.advance]
    ];

    $('#slip-lines').innerHTML = lines.map(([label, gain, retained]) => `<tr><td>${label}</td><td class="money-th">${gain === null ? '' : money(gain)}</td><td class="money-th">${retained === null ? '' : money(retained)}</td></tr>`).join('');
    $('#slip-name').textContent = employee.name;
    $('#slip-id').textContent = employee.id;
    $('#slip-poste').textContent = employee.poste;
    $('#slip-service').textContent = employee.service;
    $('#slip-net').textContent = money(employee.net);
    $('#slip-gross').textContent = money(employee.gross);
    $('#slip-retentions').textContent = money(totalRetention);
    $('#slip-payment').textContent = employee.bank.startsWith('Non') ? 'Virement à compléter' : 'Paiement par virement';
  }

  function selectPayslip(id) {
    if (!getEmployee(id)) return;
    state.selectedEmployeeId = id;
    renderPayslipList();
    renderSlip();
  }

  function goToPayslip(id) {
    state.selectedEmployeeId = id;
    state.fichesSearch = '';
    $('#fiches-search').value = '';
    renderPayslipList();
    renderSlip();
    if (state.drawerOpen) closeDrawer({ force: true, restoreFocus: false });
    navigate('fiches-de-paie');
  }

  /* ------------------------------------------------------------------------ */
  /* Calculation                                                              */
  /* ------------------------------------------------------------------------ */

  function setStepper(active, completed = []) {
    $$('.step').forEach((step) => {
      const number = Number(step.dataset.step);
      const complete = completed.includes(number);
      step.classList.toggle('is-current', number === active);
      step.classList.toggle('is-complete', complete);
      const title = $('.step-copy strong', step)?.textContent || `Étape ${number}`;
      step.setAttribute('aria-label', `${title}, ${complete ? 'terminée' : number === active ? 'en cours' : 'à venir'}`);
      if (number === active) step.setAttribute('aria-current', 'step');
      else step.removeAttribute('aria-current');
      const stepNum = $('.step-num', step);
      stepNum.innerHTML = complete
        ? icon('i-check', 'icon icon-sm')
        : String(number).padStart(2, '0');
    });
  }

  function renderCalc() {
    $$('[data-calc-view]').forEach((view) => {
      view.hidden = view.dataset.calcView !== state.calcView;
    });
    const title = $('#calc-title');
    const subtitle = $('#calc-subtitle');
    const status = $('#calc-status');
    if (!title || !subtitle || !status) return;

    status.className = 'badge badge-lg';
    if (state.validated) {
      title.textContent = 'Paie de novembre validée';
      subtitle.textContent = 'La période est clôturée. Les bulletins sont en lecture seule.';
      status.textContent = 'Validée';
      status.classList.add('badge-success');
      setStepper(null, [1, 2, 3]);
    } else if (state.calcView === 'result') {
      title.textContent = 'Le calcul de la paie est terminé';
      subtitle.textContent = '42 bulletins générés le 30/11/2026. Contrôlez les alertes et les variances avant validation.';
      status.textContent = 'Calculée';
      status.classList.add('badge-success');
      setStepper(3, [1, 2]);
    } else if (state.calcView === 'running') {
      title.textContent = 'Calcul de la paie en cours';
      subtitle.textContent = 'Les 42 bulletins de novembre sont en préparation.';
      status.textContent = 'En cours';
      status.classList.add('badge-info');
      setStepper(2, [1]);
    } else {
      title.textContent = 'Préparez votre paie de novembre';
      subtitle.textContent = 'Un dernier contrôle, puis calculez les salaires de vos équipes.';
      status.textContent = 'À calculer';
      status.classList.add('badge-warning');
      setStepper(1);
    }

    const successTitle = $('#calc-success-title');
    const successText = $('#calc-success-text');
    if (state.validated) {
      successTitle.textContent = 'La paie de novembre est validée.';
      successText.textContent = 'La période est clôturée. Les 42 bulletins sont en lecture seule et le reçu est conservé dans le journal d’audit.';
    } else {
      successTitle.textContent = 'Le calcul de la paie est terminé.';
      successText.textContent = '42 bulletins ont été générés le 30/11/2026 à 09:47. Contrôlez les alertes et les variances avant validation.';
    }

    const unreviewed = VARIANCES.filter((item) => !state.reviews.has(item.id)).length;
    const varianceCopy = unreviewed === 0
      ? 'Tous les écarts sont revus.'
      : `${unreviewed} écart${unreviewed > 1 ? 's' : ''} ${unreviewed > 1 ? 'restent' : 'reste'} à marquer comme revu${unreviewed > 1 ? 's' : ''}.`;
    $('#next-steps').innerHTML = state.validated
      ? `<li><span class="next-num">01</span><div><strong>Consulter les fiches</strong><p>Les 42 bulletins sont prêts à être distribués.</p></div></li><li><span class="next-num">02</span><div><strong>Archiver le reçu</strong><p>Le reçu est conservé dans le journal d’audit.</p></div></li><li><span class="next-num">03</span><div><strong>Préparer décembre</strong><p>La prochaine période sera ouverte après clôture.</p></div></li>`
      : `<li><span class="next-num">01</span><div><strong>Contrôler les 3 alertes</strong><p>Un salaire bas, un RIB et une fin de contrat.</p></div></li><li><span class="next-num">02</span><div><strong>Revoir les variances</strong><p>${varianceCopy}</p></div></li><li><span class="next-num">03</span><div><strong>Valider la paie</strong><p>La validation clôture la période de novembre.</p></div></li>`;

    const recalc = $('#recalc');
    if (recalc) {
      recalc.disabled = state.validated;
      recalc.title = state.validated ? 'La période est clôturée.' : '';
    }
    const validationAction = $('.result-actions [data-open-modal="validation"]');
    if (validationAction) {
      validationAction.innerHTML = state.validated
        ? `Voir le reçu${icon('i-arrow-right', 'icon')}`
        : `Valider la paie${icon('i-arrow-right', 'icon')}`;
    }
    updateTopbarStatus();
  }

  function startCalculation() {
    closeModal({ restoreFocus: false });
    if (state.route !== 'calcul-de-la-paie') navigate('calcul-de-la-paie');
    clearInterval(state.calcTimer);
    state.calcView = 'running';
    renderCalc();
    let progress = 0;
    const fill = $('#calc-progress-fill');
    const elapsed = $('#running-elapsed');
    const bar = $('#calc-progress');
    const step = $('#running-step');
    fill.style.width = '0%';
    elapsed.textContent = '0 %';
    step.textContent = 'Étape 1 sur 3 — Vérification des dossiers';
    bar.setAttribute('aria-valuenow', '0');
    state.calcTimer = setInterval(() => {
      progress = Math.min(100, progress + 4);
      fill.style.width = `${progress}%`;
      elapsed.textContent = `${progress} %`;
      bar.setAttribute('aria-valuenow', String(progress));
      if (progress < 38) step.textContent = 'Étape 1 sur 3 — Vérification des dossiers';
      else if (progress < 78) step.textContent = 'Étape 2 sur 3 — Calcul des 42 bulletins';
      else step.textContent = 'Étape 3 sur 3 — Préparation des fiches';
      if (progress >= 100) {
        clearInterval(state.calcTimer);
        state.calcTimer = null;
        state.calcView = 'result';
        renderCalc();
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
    }, 80);
  }

  function cancelCalculation() {
    clearInterval(state.calcTimer);
    state.calcTimer = null;
    state.calcView = 'ready';
    renderCalc();
    showToast('Calcul annulé', 'Aucune donnée de paie n’a été modifiée.', 'error');
  }

  /* ------------------------------------------------------------------------ */
  /* Drawer                                                                   */
  /* ------------------------------------------------------------------------ */

  function fillDrawer(employee) {
    $('#dossier-avatar').textContent = initials(employee.name);
    $('#dossier-name').textContent = employee.name;
    $('#dossier-matricule').textContent = employee.id;
    $('#dossier-contract').textContent = employee.contract;
    const status = $('#dossier-status');
    status.textContent = employee.status;
    status.className = `badge ${employee.status === 'Actif' ? 'badge-success' : employee.status === 'En congé' ? 'badge-info' : 'badge-warning'}`;
    $('#dossier-input-name').value = employee.name;
    $('#dossier-readonly-matricule').value = employee.id;
    $('#dossier-email').value = employee.email;
    $('#dossier-phone').value = employee.phone;
    $('#dossier-birth').value = employee.birth;
    $('#dossier-children').value = employee.children;
    $('#dossier-service').value = employee.service;
    $('#dossier-contract-select').value = employee.contract;
    $('#dossier-salary').value = money(employee.baseSalary);
    $('#dossier-entry').value = employee.entry;
    $('#dossier-end').value = employee.end;
    $('#dossier-role').value = employee.poste;
    $('#dossier-cnps').textContent = employee.cnps;
    $('#dossier-contrib').textContent = employee.contrib;
    $('#dossier-bank').textContent = employee.bank;
    $('#dossier-gross').textContent = money(employee.gross);
    $('#dossier-net').textContent = money(employee.net);
  }

  function openDrawer(employee, viaRoute = false) {
    if (!employee) return;
    if (!viaRoute && state.route !== 'dossier') {
      state.currentEmployeeId = employee.id;
      navigate('dossier');
      return;
    }
    if (!state.drawerOpen) state.drawerReturnFocus = document.activeElement;
    state.drawerDirty = false;
    state.discardArmed = false;
    $('#drawer-dirty').hidden = true;
    $('#drawer-dirty').textContent = 'Modifications non enregistrées';
    fillDrawer(employee);
    drawerLayer.hidden = false;
    state.drawerOpen = true;
    updateBodyLayers();
    requestAnimationFrame(() => $('[data-close-drawer]', drawerLayer)?.focus({ preventScroll: true }));
  }

  function closeDrawer({ force = false, restoreFocus = false } = {}) {
    if (!state.drawerOpen) return;
    if (state.drawerDirty && !force) return;
    drawerLayer.hidden = true;
    state.drawerOpen = false;
    state.drawerDirty = false;
    state.discardArmed = false;
    updateBodyLayers();
    if (restoreFocus && state.drawerReturnFocus && document.contains(state.drawerReturnFocus)) {
      state.drawerReturnFocus.focus({ preventScroll: true });
    }
  }

  function attemptCloseDrawer() {
    if (!state.drawerOpen) return;
    const note = $('#drawer-dirty');
    if (state.drawerDirty && !state.discardArmed) {
      state.discardArmed = true;
      note.hidden = false;
      note.textContent = 'Modifications non enregistrées · cliquez à nouveau sur Annuler pour les abandonner.';
      clearTimeout(state.discardTimer);
      state.discardTimer = setTimeout(() => {
        state.discardArmed = false;
        note.textContent = 'Modifications non enregistrées';
      }, 4000);
      return;
    }
    const restore = state.drawerReturnFocus;
    closeDrawer({ force: true });
    if (state.route === 'dossier') navigate('employes');
    else if (restore) restore.focus({ preventScroll: true });
  }

  function saveDrawer() {
    const employee = getEmployee(state.currentEmployeeId);
    if (!employee) return;
    const name = $('#dossier-input-name').value.trim();
    const base = parseMoney($('#dossier-salary').value);
    if (!name) {
      $('#dossier-input-name').setAttribute('aria-invalid', 'true');
      $('#drawer-dirty').hidden = false;
      $('#drawer-dirty').textContent = 'Indiquez le nom et le prénom avant d’enregistrer.';
      $('#dossier-input-name').focus();
      return;
    }
    if (base <= 0) {
      $('#dossier-salary').setAttribute('aria-invalid', 'true');
      $('#drawer-dirty').hidden = false;
      $('#drawer-dirty').textContent = 'Indiquez un salaire de base supérieur à zéro.';
      $('#dossier-salary').focus();
      return;
    }
    employee.name = name;
    employee.email = $('#dossier-email').value.trim();
    employee.phone = $('#dossier-phone').value.trim();
    employee.birth = $('#dossier-birth').value.trim();
    employee.children = Number($('#dossier-children').value) || 0;
    employee.service = $('#dossier-service').value;
    employee.contract = $('#dossier-contract-select').value;
    employee.baseSalary = base;
    employee.entry = $('#dossier-entry').value.trim();
    employee.end = $('#dossier-end').value.trim();
    employee.poste = $('#dossier-role').value.trim();
    state.drawerDirty = false;
    renderAll();
    closeDrawer({ force: true });
    navigate('employes');
    showToast('Dossier mis à jour', `Les informations de ${employee.name} ont été enregistrées.`);
  }

  /* ------------------------------------------------------------------------ */
  /* Render all                                                               */
  /* ------------------------------------------------------------------------ */

  function renderAll() {
    renderEmployees();
    renderElements();
    renderEtat();
    renderVariance();
    renderPayslipList();
    renderSlip();
    renderCalc();
    renderValidationState();
    applyListState();
    updateTopbarStatus();
  }

  /* ------------------------------------------------------------------------ */
  /* Demo states                                                              */
  /* ------------------------------------------------------------------------ */

  function resetDemoState() {
    clearInterval(state.calcTimer);
    clearInterval(state.bulkTimer);
    state.listState = 'default';
    state.calcView = 'ready';
    state.validated = false;
    state.reviews = new Set(DEFAULT_REVIEWS);
    state.density = 'compact';
    state.employeeSearch = '';
    state.employeeService = '';
    state.employeeStatus = '';
    state.elementsSearch = '';
    state.etatSearch = '';
    state.fichesSearch = '';
    state.dirtyElements.clear();
    state.currentEmployeeId = 'EMP-001';
    state.selectedEmployeeId = 'EMP-001';
    state.discardArmed = false;
    $('#employee-search').value = '';
    $('#employee-service').value = '';
    $('#employee-status').value = '';
    $('#elements-search').value = '';
    $('#etat-search').value = '';
    $('#fiches-search').value = '';
    switchEtatTab('bulletins');
    renderAll();
    setStateButton('default');
  }

  function handleDemoState(name) {
    if (name === 'default') {
      resetDemoState();
      return;
    }
    if (LIST_STATES.includes(name)) {
      state.listState = name;
      setStateButton(name);
      applyListState();
      if (!LIST_ROUTES.includes(state.route)) navigate('employes');
      return;
    }
    if (name === 'calc-result') {
      clearInterval(state.calcTimer);
      state.calcTimer = null;
      state.validated = false;
      state.calcView = 'result';
      state.listState = 'default';
      setStateButton(name);
      renderAll();
      navigate('calcul-de-la-paie');
      return;
    }
    if (name === 'receipt') {
      state.listState = 'default';
      applyListState();
      setStateButton(name);
      navigate('etat-des-paies', () => openModal('validation'));
      return;
    }
    if (name === 'success') {
      state.listState = 'default';
      applyListState();
      setStateButton(name);
      showSuccess({
        title: 'Votre saisie a été enregistrée.',
        text: 'Les éléments variables de novembre 2026 sont à jour. Vous pouvez passer au calcul de la paie.',
        meta: '5 employés · 130\u202F000 FCFA de primes · 45\u202F000 FCFA d’avances',
        primary: 'Fermer'
      });
    }
  }

  /* ------------------------------------------------------------------------ */
  /* Event wiring                                                             */
  /* ------------------------------------------------------------------------ */

  document.addEventListener('click', (event) => {
    const open = event.target.closest('[data-open-modal]');
    if (open) {
      event.preventDefault();
      openModal(open.dataset.openModal, open);
      return;
    }
    const close = event.target.closest('[data-close-modal]');
    if (close) {
      event.preventDefault();
      closeModal();
    }
  });

  $$('.overlay').forEach((overlay) => {
    overlay.addEventListener('click', (event) => {
      if (event.target === overlay) closeModal();
    });
  });

  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape') {
      if (userMenu && !userMenu.hidden) {
        closeUserMenu();
        userMenuButton?.focus();
        return;
      }
      if (state.activeModal) {
        event.preventDefault();
        closeModal();
        return;
      }
      if (state.drawerOpen) {
        event.preventDefault();
        attemptCloseDrawer();
        return;
      }
      return;
    }

    if (event.key === 'Tab') {
      const layer = state.activeModal || (state.drawerOpen ? drawerLayer : null);
      if (!layer) return;
      const focusable = getFocusable(layer);
      if (!focusable.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (!layer.contains(document.activeElement)) {
        event.preventDefault();
        first.focus();
      } else if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    }

    if ((event.ctrlKey || event.metaKey) && event.key === 'Enter') {
      if (state.route === 'calcul-de-la-paie' && state.calcView === 'ready' && !state.activeModal && !state.validated) {
        event.preventDefault();
        openModal('calcul');
      }
    }

    if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
      if (state.activeModal) {
        event.preventDefault();
        return;
      }
      if (state.drawerOpen) {
        event.preventDefault();
        saveDrawer();
        return;
      }
      if (state.route === 'elements-de-paie') {
        event.preventDefault();
        saveElements();
      } else if (state.route === 'parametres') {
        event.preventDefault();
        saveSettings();
      }
    }
  });

  document.addEventListener('click', (event) => {
    if (!event.target.closest('.user-menu-wrap')) closeUserMenu();
  });

  userMenuButton?.addEventListener('click', () => {
    const open = userMenu.hidden;
    userMenu.hidden = !open;
    userMenuButton.setAttribute('aria-expanded', String(open));
    if (open) requestAnimationFrame(() => getFocusable(userMenu)[0]?.focus());
  });

  $$('[data-logout]').forEach((button) => {
    button.addEventListener('click', () => {
      closeAllModals({ restoreFocus: false });
      closeDrawer({ force: true, restoreFocus: false });
      closeUserMenu();
      navigate('connexion');
    });
  });

  /* Login */
  const loginForm = $('#login-form');
  const loginError = $('#login-error');
  const loginSubmit = $('#login-submit');

  $('#password-toggle')?.addEventListener('click', () => {
    const input = $('#login-password');
    const button = $('#password-toggle');
    const showing = input.type === 'text';
    input.type = showing ? 'password' : 'text';
    button.setAttribute('aria-pressed', String(!showing));
    button.setAttribute('aria-label', showing ? 'Afficher le mot de passe' : 'Masquer le mot de passe');
    button.title = showing ? 'Afficher le mot de passe' : 'Masquer le mot de passe';
    button.innerHTML = icon(showing ? 'i-eye' : 'i-eye-off');
    input.focus({ preventScroll: true });
  });

  loginForm?.addEventListener('input', () => {
    loginError.hidden = true;
    $('#login-id').removeAttribute('aria-invalid');
    $('#login-password').removeAttribute('aria-invalid');
  });

  loginForm?.addEventListener('submit', (event) => {
    event.preventDefault();
    const id = $('#login-id');
    const password = $('#login-password');
    id.removeAttribute('aria-invalid');
    password.removeAttribute('aria-invalid');
    loginError.hidden = true;
    if (!id.value.trim() || !password.value) {
      loginError.hidden = false;
      $('#login-error-text').textContent = 'Identifiant ou mot de passe requis. Complétez les deux champs.';
      if (!id.value.trim()) id.setAttribute('aria-invalid', 'true');
      if (!password.value) password.setAttribute('aria-invalid', 'true');
      (!id.value.trim() ? id : password).focus();
      return;
    }
    loginSubmit.disabled = true;
    loginSubmit.classList.add('is-loading');
    $('.btn-label', loginSubmit).textContent = 'Connexion…';
    setTimeout(() => {
      loginSubmit.disabled = false;
      loginSubmit.classList.remove('is-loading');
      $('.btn-label', loginSubmit).textContent = 'Se connecter';
      navigate('tableau-de-bord');
      showToast('Bienvenue Marie', 'Votre espace de novembre 2026 est prêt.');
    }, 650);
  });

  /* Employees */
  $('#employee-search')?.addEventListener('input', (event) => {
    state.employeeSearch = event.target.value;
    renderEmployees();
  });
  $('#employee-service')?.addEventListener('change', (event) => {
    state.employeeService = event.target.value;
    renderEmployees();
  });
  $('#employee-status')?.addEventListener('change', (event) => {
    state.employeeStatus = event.target.value;
    renderEmployees();
  });
  $('#employee-search-clear')?.addEventListener('click', () => {
    state.employeeSearch = '';
    $('#employee-search').value = '';
    renderEmployees();
    $('#employee-search').focus();
  });

  $('#density-toggle')?.addEventListener('click', () => {
    state.density = state.density === 'compact' ? 'comfortable' : 'compact';
    $('#density-toggle').setAttribute('aria-pressed', String(state.density === 'comfortable'));
    $('#density-label').textContent = state.density === 'compact' ? 'Compacte' : 'Confortable';
    renderEmployees();
  });

  $('#employees-body')?.addEventListener('click', (event) => {
    const action = event.target.closest('[data-open-employee]');
    if (action) {
      event.stopPropagation();
      state.currentEmployeeId = action.dataset.openEmployee;
      navigate('dossier');
      return;
    }
    const row = event.target.closest('[data-employee]');
    if (row) {
      state.currentEmployeeId = row.dataset.employee;
      navigate('dossier');
    }
  });

  /* Elements */
  $('#elements-search')?.addEventListener('input', (event) => {
    state.elementsSearch = event.target.value;
    renderElements();
  });
  $('#elements-search-clear')?.addEventListener('click', () => {
    state.elementsSearch = '';
    $('#elements-search').value = '';
    renderElements();
    $('#elements-search').focus();
  });
  $('#save-elements')?.addEventListener('click', saveElements);
  $('#add-element')?.addEventListener('click', addElement);
  $('#empty-add-element')?.addEventListener('click', addElement);

  $('#elements-body')?.addEventListener('input', (event) => {
    const input = event.target.closest('[data-field]');
    if (!input || state.validated) return;
    const employee = getEmployee(input.dataset.id);
    if (!employee) return;
    const field = input.dataset.field;
    const value = field === 'abs'
      ? Math.min(30, Math.max(0, Number(input.value.replace(/[^\d]/g, '')) || 0))
      : parseMoney(input.value);
    employee[field] = value;
    employee.hasVariables = true;
    if (field === 'abs') input.value = String(value);
    markElementDirty(employee.id);
  });

  $('#elements-body')?.addEventListener('focusout', (event) => {
    const input = event.target.closest('[data-field]');
    if (!input) return;
    const employee = getEmployee(input.dataset.id);
    if (!employee) return;
    if (input.dataset.field === 'abs') input.value = String(employee.abs);
    else input.value = money(employee[input.dataset.field]);
  });

  $('#elements-body')?.addEventListener('click', (event) => {
    const button = event.target.closest('[data-edit-element]');
    if (button) openElementModal(button.dataset.editElement);
  });

  $('#elements-next')?.addEventListener('click', (event) => {
    if (state.validated) return;
    if (state.dirtyElements.size) {
      event.preventDefault();
      $('#elements-unsaved').hidden = false;
      $('#save-elements').focus();
      showToast('Enregistrez la saisie', 'Des modifications sont encore en attente pour novembre 2026.', 'error');
    }
  });

  /* Drawer */
  $$('[data-close-drawer]').forEach((button) => {
    button.addEventListener('click', attemptCloseDrawer);
  });

  [
    '#dossier-input-name', '#dossier-email', '#dossier-phone', '#dossier-birth', '#dossier-children',
    '#dossier-service', '#dossier-contract-select', '#dossier-salary', '#dossier-entry', '#dossier-end', '#dossier-role'
  ].forEach((selector) => {
    $(selector)?.addEventListener('input', () => {
      state.drawerDirty = true;
      state.discardArmed = false;
      $(selector)?.removeAttribute('aria-invalid');
      $('#drawer-dirty').hidden = false;
      $('#drawer-dirty').textContent = 'Modifications non enregistrées';
    });
    $(selector)?.addEventListener('change', () => {
      state.drawerDirty = true;
      $('#drawer-dirty').hidden = false;
    });
  });

  $('#save-dossier')?.addEventListener('click', saveDrawer);
  $('#dossier-view-slip')?.addEventListener('click', (event) => {
    event.preventDefault();
    if (state.drawerDirty) {
      $('#drawer-dirty').hidden = false;
      $('#drawer-dirty').textContent = 'Enregistrez ou annulez les modifications avant d’ouvrir la fiche.';
      showToast('Modifications en attente', 'Enregistrez le dossier ou annulez pour consulter la fiche de paie.', 'error');
      return;
    }
    goToPayslip(state.currentEmployeeId);
  });

  /* État */
  $('#etat-search')?.addEventListener('input', (event) => {
    state.etatSearch = event.target.value;
    renderEtat();
  });
  $('#etat-search-clear')?.addEventListener('click', () => {
    state.etatSearch = '';
    $('#etat-search').value = '';
    renderEtat();
    $('#etat-search').focus();
  });
  $$('[data-etat-tab]').forEach((button) => {
    button.addEventListener('click', () => switchEtatTab(button.dataset.etatTab));
  });
  $('.segmented')?.addEventListener('keydown', (event) => {
    if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
    event.preventDefault();
    const nextTab = state.etatTab === 'bulletins' ? 'variance' : 'bulletins';
    switchEtatTab(nextTab);
    $(`[data-etat-tab="${nextTab}"]`)?.focus();
  });
  $('#etat-body')?.addEventListener('click', (event) => {
    const button = event.target.closest('[data-open-slip]');
    if (button) goToPayslip(button.dataset.openSlip);
  });
  $('#variance-body')?.addEventListener('change', (event) => {
    const checkbox = event.target.closest('[data-review]');
    if (!checkbox) return;
    if (checkbox.checked) state.reviews.add(checkbox.dataset.review);
    else state.reviews.delete(checkbox.dataset.review);
    renderVariance({ focusId: checkbox.dataset.review });
  });
  $('#review-all')?.addEventListener('click', () => {
    VARIANCES.forEach((item) => state.reviews.add(item.id));
    renderVariance();
    $('#review-all')?.focus();
  });
  $('#export-etat')?.addEventListener('click', () => { state.exportScope = 'etat'; });
  $('#validate-etat')?.addEventListener('click', prepareReceipt);
  $('#receipt-etat')?.addEventListener('click', prepareReceipt);
  $('#confirm-validation')?.addEventListener('click', validatePayroll);

  /* Fiches */
  $('#fiches-search')?.addEventListener('input', (event) => {
    state.fichesSearch = event.target.value;
    renderPayslipList();
  });
  $('#fiches-search-clear')?.addEventListener('click', () => {
    state.fichesSearch = '';
    $('#fiches-search').value = '';
    renderPayslipList();
    $('#fiches-search').focus();
  });
  $('#payslip-list')?.addEventListener('click', (event) => {
    const item = event.target.closest('[data-slip]');
    if (item) selectPayslip(item.dataset.slip);
  });
  $('#slip-pdf')?.addEventListener('click', () => {
    state.exportScope = 'fiche';
    openModal('export');
  });
  $('#slip-print')?.addEventListener('click', () => {
    showToast('Impression simulée', 'Le bulletin de novembre 2026 est prêt à être imprimé dans la version finale.');
  });

  /* Calculation */
  $('#launch-calc')?.addEventListener('click', () => openModal('calcul'));
  $('#recalc')?.addEventListener('click', () => openModal('calcul'));
  $('#confirm-calc')?.addEventListener('click', startCalculation);
  $('#cancel-calc')?.addEventListener('click', cancelCalculation);

  /* Formulaires */
  document.addEventListener('focusout', (event) => {
    if (event.target.matches('[data-money-input]')) {
      const value = parseMoney(event.target.value);
      event.target.value = value ? money(value) : '';
    }
  });

  $('#apply-period')?.addEventListener('click', () => {
    closeModal();
    showToast('Période active : novembre 2026', 'Les écrans de paie affichent la période du 1er au 30 novembre 2026.');
  });
  $$('input[name="periode"]').forEach((radio) => {
    radio.addEventListener('change', () => {
      $$('.period-option').forEach((option) => {
        option.classList.toggle('is-selected', $('input', option).checked && !$('input', option).disabled);
      });
    });
  });

  $('#export-form')?.addEventListener('submit', (event) => {
    event.preventDefault();
    const format = $('input[name="export-format"]:checked')?.value || 'PDF';
    const scope = $('#export-scope').value;
    const label = scope === 'fiche' ? 'Fiche de paie individuelle' : 'État des paies · novembre 2026 · 42 employés';
    closeModal();
    showToast(`Export ${format} simulé`, `${label} · Aucun fichier n’a été créé dans ce prototype.`);
  });

  $('#employee-form')?.addEventListener('submit', (event) => {
    event.preventDefault();
    const name = $('#new-name');
    const salary = $('#new-salary');
    const entry = $('#new-entry');
    const errors = { name: false, salary: false, entry: false };
    $('#new-name-error').hidden = true;
    $('#new-salary-error').hidden = true;
    $('#new-entry-error').hidden = true;
    name.removeAttribute('aria-invalid');
    salary.removeAttribute('aria-invalid');
    entry.removeAttribute('aria-invalid');
    if (!name.value.trim()) {
      errors.name = true;
      name.setAttribute('aria-invalid', 'true');
      $('#new-name-error').hidden = false;
    }
    if (parseMoney(salary.value) <= 0) {
      errors.salary = true;
      salary.setAttribute('aria-invalid', 'true');
      $('#new-salary-error').hidden = false;
    }
    if (!/^\d{2}\/\d{2}\/\d{4}$/.test(entry.value.trim())) {
      errors.entry = true;
      entry.setAttribute('aria-invalid', 'true');
      $('#new-entry-error').hidden = false;
    }
    if (errors.name) return name.focus();
    if (errors.salary) return salary.focus();
    if (errors.entry) return entry.focus();
    const employeeName = name.value.trim();
    closeModal({ restoreFocus: false });
    showSuccess({
      title: 'Le dossier a été créé.',
      text: `${employeeName} sera inclus dans la paie de décembre 2026. L’état de novembre reste inchangé.`,
      meta: `Matricule prévu : EMP-043 · ${$('#new-service').value} · ${$('#new-contract').value}`,
      primary: 'Fermer'
    });
  });

  ['new-name', 'new-salary', 'new-entry', 'element-abs'].forEach((id) => {
    $(`#${id}`)?.addEventListener('input', () => {
      $(`#${id}`).removeAttribute('aria-invalid');
      const error = $(`#${id}-error`);
      if (error) error.hidden = true;
    });
  });

  $('#element-form')?.addEventListener('submit', (event) => {
    event.preventDefault();
    const employee = getEmployee($('#element-id').value);
    if (!employee) return;
    const abs = $('#element-abs');
    const absValue = Number(abs.value);
    if (Number.isNaN(absValue) || absValue < 0 || absValue > 30) {
      abs.setAttribute('aria-invalid', 'true');
      $('#element-abs-error').hidden = false;
      abs.focus();
      return;
    }
    employee.prime = parseMoney($('#element-prime').value);
    employee.hs = parseMoney($('#element-hs').value);
    employee.abs = absValue;
    employee.advance = parseMoney($('#element-avance').value);
    employee.hasVariables = true;
    markElementDirty(employee.id);
    closeModal({ restoreFocus: false });
    renderElements();
    showToast('Élément préparé', 'Enregistrez la saisie pour confirmer les variables de novembre.');
  });

  /* Access */
  document.addEventListener('click', (event) => {
    const alertAction = event.target.closest('[data-alert-employee]');
    if (alertAction) {
      const id = alertAction.dataset.alertEmployee;
      closeModal({ restoreFocus: false });
      state.currentEmployeeId = id;
      navigate('dossier');
      return;
    }
    const receiptVariance = event.target.closest('#receipt-variance-link');
    if (receiptVariance) {
      closeModal({ restoreFocus: false });
      switchEtatTab('variance');
      navigate('etat-des-paies');
      return;
    }
  });

  /* Settings */
  function saveSettings() {
    const companyName = ($('#company-name').value || 'Les Ateliers du Wouri').trim();
    const city = ($('#company-city').value || 'Douala').trim();
    const country = ($('#company-country').value || 'Cameroun').trim();
    const label = companyName.toUpperCase();
    $('.company-card strong').textContent = label;
    $('.company-card span').textContent = `${city}, ${country}`;
    $('.bulletin-company').textContent = label;
    $('.bulletin-location').textContent = `${city}, ${country} · FCFA (XAF)`;
    $$('.receipt-company').forEach((line) => {
      const spans = $$('span', line);
      if (spans[0]) spans[0].textContent = label;
      if (spans[1]) spans[1].textContent = `${city}, ${country} · FCFA (XAF)`;
    });
    showToast('Paramètres enregistrés', 'Les informations de l’entreprise ont été mises à jour.');
  }
  $('#save-settings')?.addEventListener('click', saveSettings);

  /* Bulk fiches */
  $('#confirm-bulk')?.addEventListener('click', () => {
    if (state.bulkRunning) return;
    clearInterval(state.bulkTimer);
    state.bulkRunning = true;
    const modal = $('[data-modal="fiches"]');
    $$('[data-close-modal]', modal).forEach((button) => { button.disabled = true; });
    $('#confirm-bulk').hidden = true;
    $('#bulk-progress').hidden = false;
    $('#bulk-note').hidden = true;
    let progress = 0;
    const fill = $('#bulk-progress-fill');
    const value = $('#bulk-progress-value');
    const label = $('#bulk-progress-label');
    const bar = $('.bulk-progress .progress');
    state.bulkTimer = setInterval(() => {
      progress = Math.min(100, progress + 4);
      fill.style.width = `${progress}%`;
      value.textContent = `${progress} %`;
      bar.setAttribute('aria-valuenow', String(progress));
      label.textContent = progress < 100 ? 'Génération des fiches…' : 'Fiches générées.';
      if (progress >= 100) {
        clearInterval(state.bulkTimer);
        state.bulkTimer = null;
        state.bulkRunning = false;
        closeModal({ restoreFocus: false });
        showSuccess({
          title: 'Les 42 fiches ont été générées.',
          text: 'Les bulletins de novembre 2026 sont prêts à être consultés et distribués. Cette génération est simulée dans le prototype.',
          meta: '42 fiches PDF · A4 · Novembre 2026',
          primary: 'Fermer'
        });
      }
    }, 70);
  });

  /* No result resets / retry */
  document.addEventListener('click', (event) => {
    if (event.target.closest('[data-reset-employees]')) resetEmployeeFilters();
    if (event.target.closest('[data-reset-elements]')) {
      state.elementsSearch = '';
      $('#elements-search').value = '';
      renderElements();
      $('#elements-search').focus();
    }
    if (event.target.closest('[data-reset-etat]')) {
      state.etatSearch = '';
      $('#etat-search').value = '';
      renderEtat();
      $('#etat-search').focus();
    }
    if (event.target.closest('[data-reset-fiches]')) {
      state.fichesSearch = '';
      $('#fiches-search').value = '';
      renderPayslipList();
      $('#fiches-search').focus();
    }
  });

  $$('[data-retry]').forEach((button) => {
    button.addEventListener('click', () => {
      state.listState = 'default';
      setStateButton('default');
      applyListState();
      renderAll();
      showToast('Liste actualisée', 'Les données de novembre 2026 ont été rechargées.');
    });
  });

  /* States panel */
  $('#states-toggle')?.addEventListener('click', () => {
    const collapsed = statesPanel.classList.toggle('is-collapsed');
    $('#states-toggle').setAttribute('aria-expanded', String(!collapsed));
  });
  $$('[data-demo-state]').forEach((button) => {
    button.addEventListener('click', () => handleDemoState(button.dataset.demoState));
  });

  /* Login / drawers close on backdrop */
  drawerLayer?.addEventListener('click', (event) => {
    if (event.target.matches('[data-close-drawer]') || event.target === drawerLayer) attemptCloseDrawer();
  });

  /* Tooltips */
  $$('.icon-btn[aria-label], .search-clear[aria-label]').forEach((button) => {
    if (!button.title) button.title = button.getAttribute('aria-label');
  });

  /* Skeleton builders */
  function buildSkeletons() {
    $$('.skeleton-table').forEach((container) => {
      const rows = Number(container.dataset.skeletonRows) || 6;
      const cols = Number(container.dataset.skeletonCols) || 6;
      container.innerHTML = Array.from({ length: rows }).map(() => {
        const templates = Array.from({ length: cols }).map((_, index) => index === 0 ? '2fr' : index === cols - 1 ? '.7fr' : '1fr').join(' ');
        return `<div class="skeleton-row" style="grid-template-columns:${templates}" aria-hidden="true">${Array.from({ length: cols }).map((_, index) => `<div class="skeleton-cell"><div class="skeleton-bar ${index % 3 === 0 ? 'short' : index % 2 === 0 ? 'medium' : ''}"></div></div>`).join('')}</div>`;
      }).join('');
    });
  }

  /* Initialization */
  buildSkeletons();
  renderAll();
  setStateButton('default');
  switchEtatTab('bulletins');

  if (!location.hash) {
    history.replaceState(null, '', `${location.pathname}${location.search}#/connexion`);
  }
  renderRoute();
})();
