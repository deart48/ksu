/* Кликабельный прототип MyVORONESH. Данные моковые, сервер не используется. */
const KEY = "myvoronesh-prototype";
const MENU = [
  { group: "Знакомство", items: [
    ["onboarding", "Онбординг"],
    ["login", "Вход"],
    ["register", "Регистрация"],
    ["forgot", "Восстановление пароля"],
  ]},
  { group: "Приложение", items: [
    ["map", "Карта"],
    ["sheet", "Шторка точки"],
    ["quests", "Квесты"],
    ["quest", "Детали квеста"],
    ["album", "Фотоальбом"],
    ["goals", "Цели"],
    ["profile", "Профиль"],
  ]},
];
const MENU_IDS = MENU.flatMap((g) => g.items.map((i) => i[0]));
const NAV = [
  ["profile", "Я", "person"],
  ["album", "Фото", "photo"],
  ["map", "Карта", "map"],
  ["quests", "Квесты", "flag"],
  ["goals", "Цели", "target"],
];
const WITH_NAV = new Set(["map", "quests", "quest", "album", "goals", "profile"]);
const POOL = ["images/vor.jpg", "images/vor2.jpg", "images/vor3.jpg", "images/vor4.jpg", "images/vor5.jpg", "images/vor6.jpg", "images/back.jpg"];
const SPARK = "M12 1.2 14.2 8.6 22 10.5 14.2 12.6 12 20.2 9.8 12.6 2 10.5 9.8 8.6Z";
const SPARK2 = "M12 4.2 13.2 9.4 18.6 10.8 13.2 12.2 12 17.6 10.8 12.2 5.4 10.8 10.8 9.4Z";

const DIFF = { easy: "Легко", medium: "Средне", hard: "Сложно" };

const state = {
  theme: "dark",
  menu: "onboarding",
  screen: "onboarding",
  added: {},
  visited: {},
  photos: {},
  profile: { name: "", email: "", birth: "" },
  detailQuestId: "architecture",
  sheetPointId: null,
  sheetAnim: true,
  dialog: null,
  lightbox: null,
  toast: "",
  menuOpen: false,
  audioId: null,
  draft: { login: "", password: "", regLogin: "", regPassword: "", email: "", showPass: false, showReg: false },
  errors: {},
  sentForgot: false,
  edit: null,
};

let lastScreen = "";
let toastTimer = 0;

function seed() {
  state.added = Object.fromEntries(DATA.added.map((id) => [id, true]));
  state.visited = Object.fromEntries(DATA.visited.map((id) => [id, true]));
  state.photos = JSON.parse(JSON.stringify(DATA.photos));
  state.profile = { ...DATA.profile };
  state.detailQuestId = "architecture";
}

function load() {
  seed();
  try {
    const raw = JSON.parse(localStorage.getItem(KEY) || "null");
    if (!raw) return;
    if (raw.theme === "light" || raw.theme === "dark") state.theme = raw.theme;
    if (raw.added) state.added = raw.added;
    if (raw.visited) state.visited = raw.visited;
    if (raw.photos) state.photos = raw.photos;
    if (raw.profile) state.profile = { ...state.profile, ...raw.profile };
    if (raw.detailQuestId) state.detailQuestId = raw.detailQuestId;
  } catch { /* оставляем пример */ }
}

function persist() {
  const { theme, added, visited, photos, profile, detailQuestId } = state;
  localStorage.setItem(KEY, JSON.stringify({ theme, added, visited, photos, profile, detailQuestId }));
}

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (ch) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  }[ch]));
}

function plural(n, one, few, many) {
  const n10 = n % 10;
  const n100 = n % 100;
  if (n10 === 1 && n100 !== 11) return one;
  if (n10 >= 2 && n10 <= 4 && (n100 < 12 || n100 > 14)) return few;
  return many;
}

function questById(id) { return DATA.quests.find((q) => q.id === id); }
function questByPoint(pid) { return DATA.quests.find((q) => q.points.some((p) => p.id === pid)); }
function pointById(pid) {
  for (const q of DATA.quests) {
    const p = q.points.find((item) => item.id === pid);
    if (p) return p;
  }
  return null;
}
function accent(q) { return q.accent[state.theme] || q.color; }
function stats(q) {
  const done = q.points.filter((p) => state.visited[p.id]).length;
  return { done, total: q.points.length, complete: done === q.points.length && q.points.length > 0 };
}
function visitedCount() { return Object.values(state.visited).filter(Boolean).length; }
function photoCount() { return Object.values(state.photos).reduce((n, arr) => n + (arr?.length || 0), 0); }
function formatMinutes(m) {
  if (m < 60) return `${m} мин`;
  const h = Math.floor(m / 60);
  const min = m % 60;
  if (!min) return h === 1 ? "1 час" : `${h} ч`;
  if (min === 30) return `${h},5 ч`;
  return `${h} ч ${min} мин`;
}

function achievements() {
  const map = Object.fromEntries(DATA.quests.map((q) => [q.id, stats(q)]));
  const visited = visitedCount();
  const photos = photoCount();
  const doneQuests = DATA.quests.filter((q) => map[q.id].complete).length;
  return [
    { id: "first", title: "Первый шаг", text: "Посетите свою первую точку", on: visited >= 1, featured: true },
    { id: "historian", title: "Историк", text: "Завершите квест «Архитектура»", on: map.architecture.complete, progress: `${map.architecture.done} из ${map.architecture.total}`, featured: true },
    { id: "expert", title: "Знаток Воронежа", text: "Завершите все квесты", on: doneQuests === DATA.quests.length, progress: `${doneQuests} из 6`, featured: true },
    { id: "explorer", title: "Исследователь", text: "Посетите 10 точек", on: visited >= 10, progress: `${Math.min(visited, 10)} из 10` },
    { id: "photo", title: "Фотограф", text: "Сделайте 10 фотографий", on: photos >= 10, progress: `${Math.min(photos, 10)} из 10` },
    { id: "master", title: "Мастер квестов", text: "Завершите свой первый квест", on: doneQuests >= 1 },
    { id: "book", title: "Книжный червь", text: "Завершите квест «Литература»", on: map.literature.complete },
    { id: "music", title: "Меломан", text: "Завершите музыкальный квест", on: map.music.complete },
    { id: "nature", title: "Любитель природы", text: "Завершите квест «Парки и скверы»", on: map.parks.complete },
    { id: "art", title: "Арт-критик", text: "Завершите квест «Уличное искусство»", on: map.street_art.complete },
  ];
}

function icon(name) {
  const p = {
    person: '<circle cx="12" cy="8" r="3.1" fill="none" stroke="currentColor" stroke-width="1.8"/><path d="M5.2 19.2c1.3-3 3.6-4.4 6.8-4.4s5.5 1.4 6.8 4.4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    photo: '<rect x="4" y="6" width="16" height="12" rx="2.5" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="12" r="2.6" fill="none" stroke="currentColor" stroke-width="1.8"/><path d="M9 6.2 10.2 4.6h3.6L15 6.2" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
    map: '<path d="M12 21s6-5.2 6-10a6 6 0 1 0-12 0c0 4.8 6 10 6 10z" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="11" r="1.7" fill="currentColor"/>',
    flag: '<path d="M6 4.5v15" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><path d="M6 5.2h9.2l-1.6 3.2 1.6 3.2H6" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
    target: '<circle cx="12" cy="12" r="7" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="12" r="3" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="12" r="1" fill="currentColor"/>',
    back: '<path d="M15 5 8 12l7 7" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
    edit: '<path d="M4 16.5V20h3.5L19 8.5 15.5 5 4 16.5z" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
    eye: '<path d="M3 12s3.2-5.5 9-5.5S21 12 21 12s-3.2 5.5-9 5.5S3 12 3 12z" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="12" r="2.2" fill="none" stroke="currentColor" stroke-width="1.8"/>',
    eyeOff: '<path d="M4 5.5 19 18" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><path d="M9.2 7.2A8.8 8.8 0 0 1 12 6.5C17.8 6.5 21 12 21 12a16 16 0 0 1-3 3.4M6.2 8.7C4.2 10.2 3 12 3 12s3.2 5.5 9 5.5c1.2 0 2.3-.2 3.3-.6" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    audio: '<path d="M4 10h3l4-3v10l-4-3H4V10z" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/><path d="M16 9.5a3.5 3.5 0 0 1 0 5M18 7.5a6 6 0 0 1 0 9" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    pin: '<path d="M12 21s5-4.4 5-8.2A5 5 0 1 0 7 12.8C7 16.6 12 21 12 21z" fill="currentColor"/>',
    check: '<path d="M5 12.5 9.2 17 19 7" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
    plus: '<path d="M12 6v12M6 12h12" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    close: '<path d="M7 7l10 10M17 7 7 17" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
    star: `<path d="${SPARK}" fill="currentColor"/>`,
  };
  return `<svg viewBox="0 0 24 24" aria-hidden="true">${p[name] || ""}</svg>`;
}

function sparkles(items) {
  return items.map((s) => {
    const pos = ["top", "left", "right", "bottom"]
      .filter((k) => s[k] != null)
      .map((k) => `${k}:${s[k]}`)
      .join(";");
    const d = s.kind === 2 ? SPARK2 : SPARK;
    if (s.kind === 3) {
      return `<i class="spark" style="${pos};width:${s.size || 6}px;height:${s.size || 6}px;border-radius:50%;background:#FFEA5C;animation-delay:${s.delay || 0}s"></i>`;
    }
    const size = s.size || 16;
    return `<svg class="spark" style="${pos};animation-delay:${s.delay || 0}s" width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true"><path d="${d}" fill="#FFEA5C"/></svg>`;
  }).join("");
}

function statusbar() {
  return `<div class="statusbar"><span>9:41</span><span class="sig" aria-hidden="true"><i></i><i></i><i></i><i></i></span></div>`;
}

function nav(active) {
  return `<nav class="nav" aria-label="Разделы приложения">${NAV.map(([id, label, ic]) => {
    const on = active === id;
    const cls = id === "map" ? "map-btn" : "";
    return `<button type="button" class="${cls}" data-go="${id}" aria-current="${on ? "true" : "false"}" aria-label="${label}">${icon(ic)}<span>${label}</span></button>`;
  }).join("")}</nav>`;
}

function glows() {
  return `<i class="glow a"></i><i class="glow b"></i>`;
}

function applyRoute(id) {
  state.menu = id;
  state.dialog = null;
  state.lightbox = null;
  state.errors = {};
  state.sheetAnim = true;
  if (id === "sheet") {
    state.screen = "map";
    state.sheetPointId = samplePoint();
    return;
  }
  state.sheetPointId = null;
  state.audioId = null;
  if (id === "quest") {
    state.screen = "quest";
    if (!questById(state.detailQuestId)) state.detailQuestId = "architecture";
    return;
  }
  state.screen = MENU_IDS.includes(id) ? id : "onboarding";
}

function samplePoint() {
  const q = DATA.quests.find((item) => state.added[item.id]) || DATA.quests[0];
  const visited = q.points.find((p) => state.visited[p.id]);
  return (visited || q.points[0]).id;
}

function cancelAudio() {
  state.audioId = null;
  window.speechSynthesis?.cancel();
}

function navigate(id, push = true) {
  cancelAudio();
  applyRoute(id);
  state.menuOpen = false;
  if (push) history.pushState({ id }, "", `#${id}`);
  render();
}

function showToast(text) {
  state.toast = text;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => {
    state.toast = "";
    render();
  }, 2400);
}

function setVisited(id, value) {
  const before = new Set(achievements().filter((a) => a.on).map((a) => a.id));
  const quest = questByPoint(id);
  const wasComplete = quest ? stats(quest).complete : false;
  state.visited[id] = value;
  const fresh = achievements().find((a) => a.on && !before.has(a.id));
  if (value && fresh) showToast(`Достижение: ${fresh.title}`);
  else if (value && quest && !wasComplete && stats(quest).complete) showToast(`Квест «${quest.title}» пройден`);
  state.sheetAnim = false;
  render();
}

function render() {
  document.documentElement.dataset.theme = state.theme;
  const rise = state.screen !== lastScreen;
  lastScreen = state.screen;
  const root = document.getElementById("app");
  const phoneScroll = root.querySelector(".scroll");
  const sheetScroll = root.querySelector(".sheet-body");
  const keep = { phone: phoneScroll?.scrollTop || 0, sheet: sheetScroll?.scrollTop || 0 };
  root.innerHTML = shell(screenHTML(rise));
  const nextPhone = root.querySelector(".scroll");
  const nextSheet = root.querySelector(".sheet-body");
  if (nextPhone) nextPhone.scrollTop = keep.phone;
  if (nextSheet) nextSheet.scrollTop = keep.sheet;
  persist();
  const names = {
    onboarding: "Онбординг", login: "Вход", register: "Регистрация", forgot: "Восстановление пароля",
    map: "Карта", sheet: "Шторка точки", quests: "Квесты", quest: "Детали квеста",
    album: "Фотоальбом", goals: "Цели", profile: "Профиль",
  };
  document.title = `MyVORONESH — ${names[state.menu] || "квесты"}`;
}

function shell(phone) {
  const menu = MENU.map((group) => `
    <h2>${group.group}</h2>
    <div class="menu">${group.items.map(([id, label]) => `
      <button type="button" data-go="${id}" aria-current="${state.menu === id ? "true" : "false"}">${label}</button>
    `).join("")}</div>`).join("");
  const seg = themeSeg();
  return `
    <div class="studio">
      <aside class="rail">
        <div>
          <div class="wordmark">MyVORONESH</div>
          <p class="rail-lead">Тестовый прототип городских квестов по Воронежу. Всё нажимается, данные учебные.</p>
        </div>
        ${menu}
        <div>
          <h2>Тема</h2>
          ${seg}
        </div>
        <button type="button" class="reset" data-action="reset">Вернуть пример</button>
      </aside>
      <div class="stage">
        <header class="topbar">
          <button type="button" class="menu-btn" data-action="menu" aria-expanded="${state.menuOpen ? "true" : "false"}">Экраны</button>
          ${state.menuOpen ? `<div class="menu-pop">${menu}</div>` : ""}
          ${seg}
        </header>
        <div class="device"><div class="phone">${phone}${overlays()}</div></div>
      </div>
    </div>`;
}

function themeSeg() {
  return `<div class="seg" role="group" aria-label="Тема оформления">
    <button type="button" data-theme-set="light" aria-pressed="${state.theme === "light" ? "true" : "false"}">Светлая</button>
    <button type="button" data-theme-set="dark" aria-pressed="${state.theme === "dark" ? "true" : "false"}">Тёмная</button>
  </div>`;
}

function overlays() {
  return `${sheetHTML()}${dialogHTML()}${lightboxHTML()}${state.toast ? `<div class="toast" role="status">${esc(state.toast)}</div>` : ""}`;
}

function screenHTML(rise) {
  const map = {
    onboarding: onboard,
    login: () => authScreen("login"),
    register: () => authScreen("register"),
    forgot: () => authScreen("forgot"),
    map: mapScreen,
    quests: questsScreen,
    quest: questScreen,
    album: albumScreen,
    goals: goalsScreen,
    profile: profileScreen,
  };
  const html = (map[state.screen] || onboard)();
  return html.replace('class="screen', `class="screen${rise ? " is-rise" : ""}`);
}

function onboard() {
  return `<section class="screen hero-photo">
    ${statusbar()}
    <div class="scroll">
      ${sparkles([
        { top: "8px", right: "28px", size: 22, delay: 0.1 },
        { top: "64px", left: "10px", size: 14, delay: 0.6, kind: 2 },
        { top: "150px", right: "8px", size: 10, delay: 1.1, kind: 3 },
        { top: "210px", left: "46px", size: 12, delay: 0.3, kind: 2 },
        { bottom: "120px", right: "36px", size: 18, delay: 0.8 },
      ])}
      <div class="brand">MyVORONESH</div>
      <h1 class="display hero onboard-hero">
        <span class="line">Воронеж:</span>
        <span class="line" style="font-size:0.62em;margin-top:10px">открой город</span>
        <span class="line" style="margin-top:8px"><span class="hl">заново</span></span>
      </h1>
      <p class="subhead">Шесть маршрутов по настоящим местам города: храмы, парки, музыка и дворы с граффити.</p>
      <div class="grow"></div>
      <div class="stack" style="margin-top:28px">
        <button type="button" class="btn" data-go="register">Регистрация</button>
        <button type="button" class="btn-dark" data-go="login">Вход</button>
      </div>
    </div>
  </section>`;
}

function authScreen(kind) {
  const titles = {
    login: ["Вход", "С возвращением", "в город"],
    register: ["Регистрация", "Новый", "маршрут"],
    forgot: ["Восстановление", "Новый", "пароль"],
  };
  const [eyebrow, a, b] = titles[kind];
  return `<section class="screen hero-photo">
    ${glows()}${statusbar()}
    <div class="scroll">
      <div class="top-row">
        <button type="button" class="back-btn" data-go="onboarding" aria-label="Назад">${icon("back")}</button>
        <div class="brand">MyVORONESH</div>
        <span style="width:42px"></span>
      </div>
      ${sparkles([
        { top: "54px", right: "18px", size: 16, delay: 0.2 },
        { top: "92px", left: "8px", size: 10, delay: 0.7, kind: 2 },
      ])}
      <p class="eyebrow">${eyebrow}</p>
      <h1 class="display hero" style="font-size:42px"><span class="line">${a}</span><span class="line"><span class="hl">${b}</span></span></h1>
      <form class="auth-card" data-form="${kind}">
        ${kind === "forgot" ? forgotFields() : kind === "register" ? registerFields() : loginFields()}
      </form>
    </div>
  </section>`;
}

function loginFields() {
  return `
    ${field("Логин", "login", "text", state.draft.login, "например, ксюша")}
    ${passField("Пароль", "password", state.draft.password, state.draft.showPass, "showPass")}
    ${state.errors.login ? `<p class="err">${esc(state.errors.login)}</p>` : ""}
    <p class="hint">Это тестовый вход: подойдёт любой логин и пароль от 6 символов. Никуда не отправляется.</p>
    <button type="submit" class="btn">Войти</button>
    <button type="button" class="linkish" data-go="forgot">Забыли пароль?</button>`;
}

function registerFields() {
  return `
    ${field("Придумайте логин", "regLogin", "text", state.draft.regLogin, "новый логин")}
    ${passField("Придумайте пароль", "regPassword", state.draft.regPassword, state.draft.showReg, "showReg")}
    ${state.errors.register ? `<p class="err">${esc(state.errors.register)}</p>` : ""}
    <p class="hint">Пароль от 6 символов. Аккаунт нигде не создаётся — это макет экрана.</p>
    <button type="submit" class="btn">Зарегистрироваться</button>
    <button type="button" class="linkish" data-go="login">Уже есть вход</button>`;
}

function forgotFields() {
  if (state.sentForgot) {
    return `<div class="ok-note">Если адрес ${esc(state.draft.email)} нам знаком, письмо с инструкцией уже в пути. В прототипе почта не уходит — можно сразу вернуться ко входу.</div>
      ${sparkles([{ top: "-6px", right: "8px", size: 14, delay: 0.2 }])}
      <button type="button" class="btn" data-go="login">Вернуться ко входу</button>`;
  }
  return `
    <p class="hint">Напишите почту — в настоящем приложении на неё придёт письмо. Здесь мы только покажем, что запрос принят.</p>
    ${field("Почта", "email", "email", state.draft.email, "name@mail.ru")}
    ${state.errors.forgot ? `<p class="err">${esc(state.errors.forgot)}</p>` : ""}
    <button type="submit" class="btn">Отправить</button>
    <button type="button" class="linkish" data-go="login">Вернуться ко входу</button>`;
}

function field(label, name, type, value, placeholder) {
  return `<div class="field"><label for="${name}">${label}</label>
    <input id="${name}" name="${name}" data-field="${name}" type="${type}" value="${esc(value)}" placeholder="${esc(placeholder)}" autocomplete="off" /></div>`;
}

function passField(label, name, value, shown, flag) {
  return `<div class="field"><label for="${name}">${label}</label>
    <div class="pass">
      <input id="${name}" data-field="${name}" type="${shown ? "text" : "password"}" value="${esc(value)}" placeholder="не короче 6 символов" autocomplete="off" />
      <button type="button" data-action="toggle-${flag}" aria-label="${shown ? "Скрыть пароль" : "Показать пароль"}">${icon(shown ? "eyeOff" : "eye")}</button>
    </div></div>`;
}

function mapScreen() {
  const pins = mapPins();
  return `<section class="screen map-screen">
    ${glows()}${statusbar()}
    <div class="map-head">
      <div>
        <div class="brand">MyVORONESH</div>
        <h1 class="display">Карта</h1>
      </div>
      ${sparkles([{ top: "4px", right: "4px", size: 14, delay: 0.4, kind: 2 }])}
    </div>
    <div class="map-wrap">
      ${mapArt()}
      ${pins.html}
      <button type="button" class="fab" data-action="open-quests">${icon("star")} Квесты</button>
      <div class="map-legend"><span><i class="swatch"></i> впереди</span><span><i class="swatch ring"></i> посещено</span></div>
      ${pins.empty ? emptyMap() : ""}
    </div>
    ${nav("map")}
  </section>`;
}

function emptyMap() {
  return `<div class="empty-map">
    ${sparkles([
      { top: "18%", left: "18%", size: 18, delay: 0.2 },
      { top: "22%", right: "16%", size: 12, delay: 0.7, kind: 2 },
      { bottom: "24%", left: "28%", size: 8, delay: 0.4, kind: 3 },
    ])}
    <h2 class="display">Пока пусто</h2>
    <p>Отметьте квесты, и на схеме появятся их точки.</p>
    <button type="button" class="btn" data-action="open-quests" style="max-width:240px">Выбрать квесты</button>
  </div>`;
}

function mapArt() {
  return `<svg class="map-art" viewBox="0 0 390 640" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <rect width="390" height="640" fill="var(--map-land)"/>
    <path d="M268 -10c28 70 6 120 28 190 24 74-18 120 10 200 22 64-8 110 16 180 16 48-6 80 18 100H420V-10H268z" fill="var(--map-water)"/>
    <ellipse cx="150" cy="150" rx="54" ry="30" fill="var(--map-park)"/>
    <ellipse cx="210" cy="250" rx="36" ry="22" fill="var(--map-park)"/>
    <ellipse cx="96" cy="360" rx="48" ry="28" fill="var(--map-park)"/>
    <ellipse cx="188" cy="470" rx="40" ry="24" fill="var(--map-park)"/>
    <g fill="var(--map-block)">
      <rect x="28" y="46" width="54" height="36" rx="8"/><rect x="90" y="40" width="70" height="42" rx="8"/>
      <rect x="172" y="52" width="48" height="30" rx="8"/><rect x="36" y="100" width="80" height="34" rx="8"/>
      <rect x="128" y="104" width="60" height="40" rx="8"/><rect x="40" y="196" width="62" height="36" rx="8"/>
      <rect x="114" y="188" width="78" height="32" rx="8"/><rect x="48" y="250" width="50" height="40" rx="8"/>
      <rect x="110" y="292" width="70" height="34" rx="8"/><rect x="36" y="310" width="58" height="30" rx="8"/>
      <rect x="150" y="340" width="64" height="36" rx="8"/><rect x="42" y="400" width="72" height="34" rx="8"/>
      <rect x="126" y="408" width="54" height="40" rx="8"/><rect x="48" y="470" width="60" height="32" rx="8"/>
      <rect x="120" y="500" width="80" height="30" rx="8"/><rect x="40" y="540" width="90" height="36" rx="8"/>
    </g>
    <g fill="none" stroke="var(--map-road)" stroke-width="3" stroke-linecap="round">
      <path d="M20 80H240"/><path d="M18 168H250"/><path d="M16 280H236"/><path d="M24 390H230"/><path d="M20 500H220"/>
      <path d="M78 10V620"/><path d="M150 10V620"/><path d="M214 30V600"/>
    </g>
    <g fill="var(--map-label)" font-family="Golos Text, sans-serif" font-size="11">
      <text x="286" y="300" transform="rotate(90 286 300)">водохранилище</text>
      <text x="92" y="156">центр</text>
      <text x="70" y="430">парки</text>
    </g>
  </svg>`;
}

function mapPins() {
  const points = [];
  DATA.quests.filter((q) => state.added[q.id]).forEach((q) => {
    q.points.forEach((p) => points.push({ ...p, color: accent(q) }));
  });
  if (!points.length) return { html: "", empty: true };
  const placed = [];
  const html = points.map((p) => {
    let x = ((p.lng - 39.095) / (39.248 - 39.095)) * 84 + 8;
    let y = ((51.712 - p.lat) / (51.712 - 51.632)) * 86 + 6;
    const base = { x, y };
    let n = 0;
    while (placed.some((q) => Math.hypot(q.x - x, q.y - y) < 5.4) && n < 10) {
      const ang = n * 1.9;
      const rad = 4.2 + n * 0.7;
      x = base.x + Math.cos(ang) * rad * 0.42;
      y = base.y + Math.sin(ang) * rad * 0.55;
      n += 1;
    }
    x = Math.max(6, Math.min(92, x));
    y = Math.max(8, Math.min(90, y));
    placed.push({ x, y });
    const visited = !!state.visited[p.id];
    const active = state.sheetPointId === p.id;
    return `<button type="button" class="pin${visited ? " visited" : ""}${active ? " active" : ""}" style="left:${x}%;top:${y}%;--pin:${p.color}" data-point="${esc(p.id)}" aria-label="${esc(p.title)}"></button>`;
  }).join("");
  return { html, empty: false };
}

function questsScreen() {
  const added = DATA.quests.filter((q) => state.added[q.id]);
  const visited = visitedCount();
  const photos = photoCount();
  const cards = DATA.quests.map((q) => {
    const st = stats(q);
    const color = accent(q);
    const on = !!state.added[q.id];
    return `<article class="qcard" data-quest="${q.id}" role="link" tabindex="0">
      <span class="qthumb tone" style="background-image:url('${q.cover}')"></span>
      <span class="qbody">
        <span class="qtitle display"><i class="mark" style="background:${color}"></i><span>${esc(q.title)}</span></span>
        <span class="qmeta">${st.total} ${plural(st.total, "точка", "точки", "точек")} · ${formatMinutes(q.minutes)}</span>
        <span class="bar-row">
          <span class="bar"><i style="width:${Math.round((st.done / st.total) * 100)}%;background:${color}"></i></span>
          <span class="bar-n">${st.done}/${st.total}</span>
        </span>
        <button type="button" class="${on ? "badge" : "add-chip"}" data-add="${q.id}">${on ? "Добавлено" : "Добавить"}</button>
      </span>
    </article>`;
  }).join("");
  return `<section class="screen">
    ${glows()}${statusbar()}
    <div class="scroll with-dock">
      <div class="brand-row">
        <div class="brand">MyVORONESH</div>
        <button type="button" class="icon-btn" data-go="profile" aria-label="Профиль">${icon("person")}</button>
      </div>
      ${sparkles([
        { top: "46px", right: "18px", size: 20, delay: 0.15 },
        { top: "78px", left: "0", size: 12, delay: 0.7, kind: 2 },
        { top: "128px", right: "70px", size: 8, delay: 1.1, kind: 3 },
        { top: "168px", left: "120px", size: 11, delay: 0.4, kind: 2 },
      ])}
      <p class="eyebrow">Все квесты</p>
      <h1 class="display hero"><span class="line">Выбери свой</span><span class="line"><span class="hl">путь</span></span></h1>
      <div class="meta-pill">
        <span><b>${added.length}</b> ${plural(added.length, "квест", "квеста", "квестов")}</span>
        <i class="dotsep"></i>
        <span><b>${visited}</b> ${plural(visited, "точка", "точки", "точек")}</span>
        <i class="dotsep"></i>
        <span><b>${photos}</b> фото</span>
      </div>
      ${cards}
    </div>
    <div class="dock"><button type="button" class="btn" data-go="map">Начать маршрут →</button></div>
    ${nav("quests")}
  </section>`;
}

function questScreen() {
  const q = questById(state.detailQuestId) || DATA.quests[0];
  const st = stats(q);
  const color = accent(q);
  const on = !!state.added[q.id];
  const points = q.points.map((p, i) => {
    const seen = !!state.visited[p.id];
    return `<button type="button" class="point" data-point="${esc(p.id)}">
      <span class="num${seen ? " on" : ""}">${seen ? icon("check") : i + 1}</span>
      <span><b>${esc(p.title)}</b><small>${esc(p.address)}</small></span>
      <i class="mark" style="background:${color};width:8px;height:8px;border-radius:50%"></i>
    </button>`;
  }).join("");
  return `<section class="screen">
    ${glows()}${statusbar()}
    <div class="scroll">
      <div class="top-row">
        <button type="button" class="back-btn" data-go="quests" aria-label="Назад">${icon("back")}</button>
        <div class="brand">Квест</div>
        <button type="button" class="${on ? "badge" : "add-chip"}" data-add="${q.id}" style="position:static">${on ? "Добавлено" : "Добавить"}</button>
      </div>
      ${sparkles([
        { top: "58px", right: "12px", size: 18, delay: 0.2 },
        { top: "96px", left: "6px", size: 11, delay: 0.8, kind: 2 },
      ])}
      <h1 class="display hero" style="font-size:40px;margin-top:16px">${esc(q.title)}</h1>
      <div class="chips">
        <span class="chip">${DIFF[q.difficulty] || q.difficulty}</span>
        <span class="chip">${formatMinutes(q.minutes)}</span>
        <span class="chip">${st.total} ${plural(st.total, "точка", "точки", "точек")}</span>
      </div>
      <div class="block-card progress-card">
        <div class="nums"><span>Прогресс</span><b>${st.done} из ${st.total}</b></div>
        <div class="bar"><i style="width:${Math.round((st.done / st.total) * 100)}%;background:${color}"></i></div>
      </div>
      <p class="subhead">${esc(q.description)}</p>
      <p class="eyebrow">Точки по порядку</p>
      ${points}
      <div style="height:12px"></div>
      <button type="button" class="btn" data-go="map" style="position:relative">
        ${st.complete ? "Квест пройден" : "Открыть на карте"}
      </button>
      ${st.complete ? sparkles([
        { bottom: "28px", right: "18px", size: 16, delay: 0.1 },
        { bottom: "18px", left: "22px", size: 12, delay: 0.5, kind: 2 },
      ]) : ""}
    </div>
    ${nav("quests")}
  </section>`;
}

function albumScreen() {
  const groups = [];
  DATA.quests.forEach((q) => {
    q.points.forEach((p) => {
      const photos = state.photos[p.id];
      if (photos?.length) groups.push({ q, p, photos });
    });
  });
  const body = groups.length ? groups.map(({ q, p, photos }) => `
    <section class="album-group">
      <h3 class="display"><i class="mark" style="background:${accent(q)};width:8px;height:8px;border-radius:50%"></i>${esc(p.title)}</h3>
      <div class="grid-photos">
        ${photos.map((src, i) => `<button type="button" data-light="${esc(src)}" aria-label="Фото ${i + 1}"><img src="${esc(src)}" alt="" /></button>`).join("")}
      </div>
    </section>`).join("") : `
    <div class="empty-block">
      ${sparkles([
        { top: "0", left: "18%", size: 20, delay: 0.2 },
        { top: "10px", right: "16%", size: 14, delay: 0.6, kind: 2 },
        { top: "70px", left: "8%", size: 8, delay: 0.9, kind: 3 },
        { top: "64px", right: "10%", size: 16, delay: 0.3 },
      ])}
      <h2 class="display">Пока нет<br>фотографий</h2>
      <p>Посещайте точки квестов и добавляйте фото в шторке места.</p>
    </div>`;
  return `<section class="screen">
    ${glows()}${statusbar()}
    <div class="scroll">
      <div class="brand">MyVORONESH</div>
      ${sparkles([{ top: "36px", right: "16px", size: 16, delay: 0.2 }])}
      <p class="eyebrow">Фотоальбом</p>
      <h1 class="display hero" style="font-size:42px"><span class="line">Ваши</span> <span class="hl">кадры</span></h1>
      <p class="subhead">Снимки собраны по точкам маршрута.</p>
      ${body}
    </div>
    ${nav("album")}
  </section>`;
}

function goalsScreen() {
  const items = achievements();
  const featured = items.filter((a) => a.featured);
  const rest = items.filter((a) => !a.featured);
  const visited = visitedCount();
  const total = DATA.quests.reduce((n, q) => n + q.points.length, 0);
  const doneQuests = DATA.quests.filter((q) => stats(q).complete).length;
  const photos = photoCount();
  return `<section class="screen">
    ${glows()}${statusbar()}
    <div class="scroll">
      <div class="brand">MyVORONESH</div>
      ${sparkles([
        { top: "34px", right: "20px", size: 18, delay: 0.15 },
        { top: "70px", left: "4px", size: 11, delay: 0.6, kind: 2 },
        { top: "120px", right: "46px", size: 8, delay: 1, kind: 3 },
      ])}
      <p class="eyebrow">Цели</p>
      <h1 class="display hero" style="font-size:44px"><span class="line">Ваши</span> <span class="hl">цели</span></h1>
      <p class="eyebrow">Прогресс по квестам</p>
      <div class="stats">
        <div><b>${doneQuests}</b><span>${plural(doneQuests, "квест", "квеста", "квестов")}</span></div>
        <div><b>${visited}</b><span>${plural(visited, "точка", "точки", "точек")}</span></div>
        <div><b>${photos}</b><span>фото</span></div>
      </div>
      <div class="donut-wrap">
        ${donut(visited, total)}
        <div class="legend">
          ${DATA.quests.map((q) => {
            const st = stats(q);
            return `<p><i class="mark" style="background:${accent(q)};width:8px;height:8px;border-radius:50%;flex:none"></i><b>${esc(q.title)}</b><span>${st.done}/${st.total}</span></p>`;
          }).join("")}
        </div>
      </div>
      <p class="eyebrow">Достижения</p>
      ${featured.map(achCard).join("")}
      <div class="pair">${rest.map(achCard).join("")}</div>
    </div>
    ${nav("goals")}
  </section>`;
}

function achCard(a) {
  return `<article class="ach${a.on ? " on" : ""}">
    <div class="medal">${a.on ? icon("star") : icon("target")}</div>
    <div>
      <h3 class="display">${esc(a.title)}</h3>
      <p>${esc(a.text)}</p>
      ${a.progress && !a.on ? `<div class="mini-progress bar"><i style="width:${progressWidth(a.progress)};background:var(--yellow)"></i></div>` : ""}
      ${a.on ? sparkles([{ top: "8px", right: "10px", size: 12, delay: 0.3, kind: 2 }]) : ""}
    </div>
  </article>`;
}

function progressWidth(text) {
  const m = /(\d+)\s*из\s*(\d+)/.exec(text);
  if (!m || m[2] === "0") return "0%";
  return `${Math.round((Number(m[1]) / Number(m[2])) * 100)}%`;
}

function donut(visited, total) {
  const r = 54;
  const c = 2 * Math.PI * r;
  const gap = 6;
  const slices = DATA.quests.map((q) => ({ q, ...stats(q) }));
  const sum = slices.reduce((n, s) => n + s.total, 0) || 1;
  let offset = 0;
  const arcs = slices.map((s) => {
    const len = (s.total / sum) * c;
    const fill = Math.max(0, (s.done / s.total) * len - (s.done ? 1 : 0));
    const dash = `${fill} ${c - fill}`;
    const el = `<circle cx="75" cy="75" r="${r}" fill="none" stroke="${accent(s.q)}" stroke-width="12" stroke-dasharray="${dash}" stroke-dashoffset="${-offset}" />`;
    offset += len;
    return el;
  }).join("");
  const pct = total ? Math.round((visited / total) * 100) : 0;
  return `<div class="donut" aria-hidden="true">
    <svg viewBox="0 0 150 150">
      <circle cx="75" cy="75" r="${r}" fill="none" stroke="var(--line)" stroke-width="12" stroke-dasharray="${c - gap}" />
      ${arcs}
    </svg>
    <div class="center">${pct}%<small>пройдено</small></div>
  </div>`;
}

function profileScreen() {
  const name = state.profile.name.trim() || "Пользователь";
  const initials = name.split(/\s+/).slice(0, 2).map((w) => w[0]).join("").toUpperCase();
  return `<section class="screen">
    ${glows()}${statusbar()}
    <div class="scroll">
      <div class="top-row">
        <span style="width:42px"></span>
        <div class="brand">Я</div>
        <button type="button" class="icon-btn" data-action="edit-profile" aria-label="Редактировать">${icon("edit")}</button>
      </div>
      ${sparkles([
        { top: "52px", right: "54px", size: 16, delay: 0.2 },
        { top: "120px", left: "48px", size: 12, delay: 0.7, kind: 2 },
        { top: "78px", left: "36px", size: 7, delay: 1, kind: 3 },
      ])}
      <div class="avatar" aria-hidden="true">${esc(initials)}</div>
      <p class="hint" style="text-align:center">Нажмите карандаш, чтобы изменить имя</p>
      <h1 class="display profile-name">${esc(name)}</h1>
      <p class="profile-mail">${esc(state.profile.email || "почта не указана")}${state.profile.birth ? ` · ${esc(state.profile.birth)}` : ""}</p>
      <div class="row-card">
        <span>Тёмная тема</span>
        <button type="button" class="switch" role="switch" aria-checked="${state.theme === "dark" ? "true" : "false"}" data-action="toggle-theme" aria-label="Тёмная тема"><i></i></button>
      </div>
      <div class="block-card help">
        <b>Нужна помощь?</b>
        <span class="hint">Напишите в Telegram: @helpme</span>
      </div>
      <button type="button" class="btn-ghost" data-action="logout" style="margin-top:8px">Выйти</button>
    </div>
    ${nav("profile")}
  </section>`;
}

function sheetHTML() {
  if (!state.sheetPointId) return "";
  const point = pointById(state.sheetPointId);
  if (!point) return "";
  const quest = questByPoint(point.id);
  const color = accent(quest);
  const photos = state.photos[point.id] || [];
  const cover = photos[0];
  const playing = state.audioId === point.id;
  const visited = !!state.visited[point.id];
  return `<div class="sheet-back" data-close="sheet">
    <div class="sheet${state.sheetAnim ? "" : " no-anim"}" data-stop>
      <div class="grabber"></div>
      <div class="sheet-body">
        ${cover
          ? `<div class="cover tone" style="background-image:url('${esc(cover)}')"><i class="shade"></i></div>`
          : `<div class="cover ph" style="box-shadow:inset 4px 0 0 ${color}"></div>`}
        ${sparkles([{ top: "8px", right: "8px", size: 16, delay: 0.2 }, { top: "36px", left: "12px", size: 10, delay: 0.6, kind: 2 }])}
        <h2 class="display">${esc(point.title)}</h2>
        <p class="addr">${icon("pin")}<span>${esc(point.address)}</span></p>
        <p class="desc">${esc(point.description)}</p>
        <div class="row-card">
          <span>Посетил</span>
          <button type="button" class="switch" role="switch" aria-checked="${visited ? "true" : "false"}" data-visit="${esc(point.id)}" aria-label="Посетил"><i></i></button>
        </div>
        <button type="button" class="btn${playing ? "" : "-ghost"} audio-btn" data-audio="${esc(point.id)}">
          ${playing ? `<span class="bars" aria-hidden="true"><i></i><i></i><i></i></span> Остановить` : `${icon("audio")} Слушать аудиогид`}
        </button>
        ${playing ? `<p class="hint" style="margin-top:8px">Сейчас звучит короткий рассказ об этом месте. Если голос не слышно, текст всё равно перед вами выше.</p>` : ""}
        <div class="block-card" style="margin-top:12px">
          <p class="section-label">Ваши фото${photos.length ? ` · ${photos.length} шт.` : ""}</p>
          <div class="photo-row">
            ${photos.map((src, i) => `<div class="uphoto"><img src="${esc(src)}" alt="Фото пользователя" /><button type="button" class="x" data-del-photo="${esc(point.id)}:${i}" aria-label="Удалить фото">×</button></div>`).join("")}
            <button type="button" class="add-photo" data-add-photo="${esc(point.id)}" aria-label="Добавить фото">${icon("plus")}</button>
          </div>
        </div>
      </div>
    </div>
  </div>`;
}

function dialogHTML() {
  if (state.dialog === "quests") return questDialog();
  if (state.dialog === "edit") return editDialog();
  if (state.dialog === "logout") return logoutDialog();
  return "";
}

function questDialog() {
  const any = DATA.quests.some((q) => state.added[q.id]);
  const rows = DATA.quests.map((q) => {
    const on = !!state.added[q.id];
    const st = stats(q);
    return `<button type="button" class="q-switch" data-add="${q.id}">
      <i class="mark" style="background:${accent(q)}"></i>
      <span><strong>${esc(q.title)}</strong><small>${st.total} ${plural(st.total, "точка", "точки", "точек")} · ${formatMinutes(q.minutes)}</small></span>
      <span class="check${on ? " on" : ""}">${on ? icon("check") : ""}</span>
    </button>`;
  }).join("");
  return `<div class="modal-back" data-close="dialog"><div class="modal" data-stop>
    ${sparkles([{ top: "12px", right: "16px", size: 16, delay: 0.2 }, { top: "28px", left: "14px", size: 10, delay: 0.5, kind: 2 }])}
    <h2 class="display">Выбери свой<br><span class="hl">путь</span></h2>
    <p class="hint">${any ? "Отмеченные квесты видны на карте." : "Нет активных квестов. Выберите хотя бы один."}</p>
    ${rows}
    <button type="button" class="btn" data-action="close-dialog" style="margin-top:12px">Готово</button>
  </div></div>`;
}

function editDialog() {
  const e = state.edit || state.profile;
  return `<div class="modal-back" data-close="dialog"><form class="modal" data-form="profile" data-stop>
    <h2 class="display" style="font-size:28px">Ваше <span class="hl">имя</span></h2>
    ${field("Имя", "editName", "text", e.name, "Как к вам обращаться")}
    ${field("Дата рождения", "editBirth", "text", e.birth, "дд.мм.гггг")}
    ${field("Почта", "editEmail", "email", e.email, "name@mail.ru")}
    ${state.errors.profile ? `<p class="err">${esc(state.errors.profile)}</p>` : ""}
    <button type="submit" class="btn">Сохранить</button>
    <button type="button" class="btn-ghost" data-action="close-dialog">Отмена</button>
  </form></div>`;
}

function logoutDialog() {
  return `<div class="modal-back" data-close="dialog"><div class="modal" data-stop>
    ${sparkles([{ top: "14px", right: "18px", size: 14, delay: 0.3 }])}
    <h2 class="display" style="font-size:30px">Выйти?</h2>
    <p class="hint">Прогулка останется на этом устройстве. Можно зайти снова с любого логина.</p>
    <div class="stack">
      <button type="button" class="btn" data-action="confirm-logout">Выйти</button>
      <button type="button" class="btn-ghost" data-action="close-dialog">Остаться</button>
    </div>
  </div></div>`;
}

function lightboxHTML() {
  if (!state.lightbox) return "";
  return `<div class="light-back" data-close="light">
    <button type="button" class="xbig" data-action="close-light" aria-label="Закрыть">×</button>
    <img src="${esc(state.lightbox)}" alt="Фото из альбома" />
  </div>`;
}

function validEmail(v) { return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v); }
function validDate(s) {
  if (!s) return true;
  const m = /^(\d{2})\.(\d{2})\.(\d{4})$/.exec(s);
  if (!m) return false;
  const d = +m[1]; const mo = +m[2]; const y = +m[3];
  const dt = new Date(y, mo - 1, d);
  const today = new Date();
  return dt.getFullYear() === y && dt.getMonth() === mo - 1 && dt.getDate() === d && y > 1900 && dt <= today;
}

function onSubmit(form) {
  const kind = form.dataset.form;
  if (kind === "login") {
    if (!state.draft.login.trim()) { state.errors = { login: "Введите логин" }; render(); return; }
    if (state.draft.password.length < 6) { state.errors = { login: "Пароль должен быть не менее 6 символов" }; render(); return; }
    state.errors = {};
    navigate("map");
    showToast(`С возвращением, ${state.profile.name.split(" ")[0] || "путешественник"}`);
    render();
    return;
  }
  if (kind === "register") {
    if (!state.draft.regLogin.trim()) { state.errors = { register: "Придумайте логин" }; render(); return; }
    if (state.draft.regPassword.length < 6) { state.errors = { register: "Пароль должен быть не менее 6 символов" }; render(); return; }
    state.errors = {};
    navigate("map");
    showToast("Вы в городе. Можно выбирать маршрут.");
    render();
    return;
  }
  if (kind === "forgot") {
    if (!validEmail(state.draft.email.trim())) { state.errors = { forgot: "Введите корректный email" }; render(); return; }
    state.errors = {};
    state.sentForgot = true;
    render();
    return;
  }
  if (kind === "profile") {
    const name = (state.edit?.name || "").trim();
    const birth = (state.edit?.birth || "").trim();
    const email = (state.edit?.email || "").trim();
    if (!name) { state.errors = { profile: "Имя обязательно" }; render(); return; }
    if (!validDate(birth)) { state.errors = { profile: "Дата в формате дд.мм.гггг" }; render(); return; }
    if (email && !validEmail(email)) { state.errors = { profile: "Почта выглядит неполной" }; render(); return; }
    state.profile = { name, birth, email };
    state.dialog = null;
    state.errors = {};
    showToast("Профиль сохранён");
    render();
  }
}

function toggleAdd(id) {
  const before = new Set(achievements().filter((a) => a.on).map((a) => a.id));
  state.added[id] = !state.added[id];
  const q = questById(id);
  if (state.added[id]) showToast(`«${q.title}» добавлен в маршрут`);
  else showToast(`«${q.title}» убран из маршрута`);
  const fresh = achievements().find((a) => a.on && !before.has(a.id));
  if (fresh) state.toast = `Достижение: ${fresh.title}`;
  render();
}

function openSheet(id) {
  cancelAudio();
  state.sheetAnim = state.sheetPointId !== id;
  state.sheetPointId = id;
  state.dialog = null;
  render();
}

function bind() {
  const root = document.getElementById("app");
  root.addEventListener("click", (e) => {
    const go = e.target.closest("[data-go]");
    if (go) { navigate(go.dataset.go); return; }
    const theme = e.target.closest("[data-theme-set]");
    if (theme) { state.theme = theme.dataset.themeSet; render(); return; }
    const action = e.target.closest("[data-action]");
    if (action) { runAction(action.dataset.action); return; }
    const add = e.target.closest("[data-add]");
    if (add) { toggleAdd(add.dataset.add); return; }
    const quest = e.target.closest("[data-quest]");
    if (quest) { state.detailQuestId = quest.dataset.quest; navigate("quest"); return; }
    const point = e.target.closest("[data-point]");
    if (point) { openSheet(point.dataset.point); return; }
    const visit = e.target.closest("[data-visit]");
    if (visit) { setVisited(visit.dataset.visit, !state.visited[visit.dataset.visit]); return; }
    const audio = e.target.closest("[data-audio]");
    if (audio) { toggleAudio(audio.dataset.audio); return; }
    const addPhoto = e.target.closest("[data-add-photo]");
    if (addPhoto) { addPhotoTo(addPhoto.dataset.addPhoto); return; }
    const del = e.target.closest("[data-del-photo]");
    if (del) {
      const [pid, index] = del.dataset.delPhoto.split(":");
      state.photos[pid]?.splice(Number(index), 1);
      if (state.photos[pid] && !state.photos[pid].length) delete state.photos[pid];
      state.sheetAnim = false;
      render();
      return;
    }
    const light = e.target.closest("[data-light]");
    if (light) { state.lightbox = light.dataset.light; render(); return; }
    const closer = e.target.closest("[data-close]");
    if (closer && e.target === closer) {
      if (closer.dataset.close === "sheet") closeSheet();
      else if (closer.dataset.close === "light") { state.lightbox = null; render(); }
      else { state.dialog = null; render(); }
    }
  });
  root.addEventListener("input", (e) => {
    const field = e.target.dataset?.field;
    if (!field) return;
    if (field.startsWith("edit")) {
      state.edit = state.edit || { ...state.profile };
      const key = field === "editName" ? "name" : field === "editBirth" ? "birth" : "email";
      state.edit[key] = e.target.value;
      return;
    }
    state.draft[field] = e.target.value;
  });
  root.addEventListener("keydown", (e) => {
    if (e.key !== "Enter") return;
    const card = e.target.closest?.(".qcard");
    if (!card || e.target.closest("[data-add]")) return;
    state.detailQuestId = card.dataset.quest;
    navigate("quest");
  });
  root.addEventListener("submit", (e) => {
    const form = e.target.closest("form");
    if (!form) return;
    e.preventDefault();
    onSubmit(form);
  });
  document.addEventListener("keydown", (e) => {
    if (e.key !== "Escape") return;
    if (state.lightbox) { state.lightbox = null; render(); return; }
    if (state.dialog) { state.dialog = null; render(); return; }
    if (state.sheetPointId) closeSheet();
  });
  window.addEventListener("popstate", () => {
    const id = (location.hash || "#onboarding").slice(1);
    cancelAudio();
    applyRoute(MENU_IDS.includes(id) ? id : "onboarding");
    render();
  });
}

function runAction(action) {
  if (action === "menu") { state.menuOpen = !state.menuOpen; render(); return; }
  if (action === "reset") {
    localStorage.removeItem(KEY);
    seed();
    showToast("Снова пример прогулки");
    render();
    return;
  }
  if (action === "open-quests") { state.dialog = "quests"; render(); return; }
  if (action === "close-dialog") { state.dialog = null; render(); return; }
  if (action === "edit-profile") {
    state.edit = { ...state.profile };
    state.errors = {};
    state.dialog = "edit";
    render();
    return;
  }
  if (action === "toggle-theme") {
    state.theme = state.theme === "dark" ? "light" : "dark";
    render();
    return;
  }
  if (action === "logout") { state.dialog = "logout"; render(); return; }
  if (action === "confirm-logout") { state.dialog = null; navigate("onboarding"); return; }
  if (action === "close-light") { state.lightbox = null; render(); return; }
  if (action === "toggle-showPass") { state.draft.showPass = !state.draft.showPass; render(); return; }
  if (action === "toggle-showReg") { state.draft.showReg = !state.draft.showReg; render(); return; }
}

function closeSheet() {
  cancelAudio();
  state.sheetPointId = null;
  if ((location.hash || "") === "#sheet") navigate("map");
  else render();
}

function toggleAudio(id) {
  const point = pointById(id);
  if (!point) return;
  if (state.audioId === id) {
    cancelAudio();
    state.sheetAnim = false;
    render();
    return;
  }
  cancelAudio();
  state.audioId = id;
  state.sheetAnim = false;
  const text = `${point.title}. ${point.short}. ${point.description}`;
  if (window.speechSynthesis) {
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = "ru-RU";
    utter.rate = 0.96;
    utter.onend = () => {
      if (state.audioId === id) {
        state.audioId = null;
        state.sheetAnim = false;
        render();
      }
    };
    window.speechSynthesis.speak(utter);
  }
  render();
}

function addPhotoTo(id) {
  const before = new Set(achievements().filter((a) => a.on).map((a) => a.id));
  const list = state.photos[id] || (state.photos[id] = []);
  if (list.length >= 4) {
    showToast("В этой точке уже четыре кадра");
    state.sheetAnim = false;
    render();
    return;
  }
  list.push(POOL[list.length % POOL.length]);
  const fresh = achievements().find((a) => a.on && !before.has(a.id));
  showToast(fresh ? `Достижение: ${fresh.title}` : "Фото добавлено");
  state.sheetAnim = false;
  render();
}

load();
const start = (location.hash || "#onboarding").slice(1);
applyRoute(MENU_IDS.includes(start) ? start : "onboarding");
history.replaceState({ id: state.menu }, "", `#${state.menu}`);
bind();
render();
