import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Bell,
  Camera,
  ChevronRight,
  Clock,
  Cloud,
  Compass,
  Folder,
  Gamepad2,
  Grid,
  Headphones,
  Home,
  Info,
  Lock,
  MessageCircle,
  Music,
  Palette,
  Pencil,
  Phone,
  Search,
  Settings,
  Smartphone,
  Video,
  Wrench,
  X,
  Zap,
} from 'lucide-react';

export type LauncherTheme = 'light' | 'dark' | 'amoled';
export type IconShape =
  | 'squircle'
  | 'circle'
  | 'rounded'
  | 'teardrop'
  | 'hexagon'
  | 'system';

type CategoryKey = 'social' | 'games' | 'tools' | 'media' | 'productivity' | 'system';

interface PreviewApp {
  id: string;
  label: string;
  category: CategoryKey;
  bg: string;
  icon: React.ReactNode;
  pinned?: boolean;
  dock?: boolean;
}

const SAMPLE_APPS: PreviewApp[] = [
  { id: 'phone', label: 'الهاتف', category: 'social', bg: 'linear-gradient(135deg,#0f9d58,#1e8e3e)', icon: <Phone className="w-5 h-5 text-white" />, dock: true },
  { id: 'messages', label: 'الرسائل', category: 'social', bg: 'linear-gradient(135deg,#0284c7,#38bdf8)', icon: <MessageCircle className="w-5 h-5 text-white" />, dock: true },
  { id: 'camera', label: 'الكاميرا', category: 'media', bg: 'linear-gradient(135deg,#334155,#64748b)', icon: <Camera className="w-5 h-5 text-white" />, dock: true },
  { id: 'browser', label: 'المتصفح', category: 'tools', bg: 'linear-gradient(135deg,#0ea5e9,#0284c7)', icon: <Compass className="w-5 h-5 text-white" />, dock: true },
  { id: 'youtube', label: 'يوتيوب', category: 'media', bg: 'linear-gradient(135deg,#dc2626,#ef4444)', icon: <Video className="w-5 h-5 text-white" />, pinned: true },
  { id: 'music', label: 'موسيقى', category: 'media', bg: 'linear-gradient(135deg,#0d9488,#14b8a6)', icon: <Music className="w-5 h-5 text-white" />, pinned: true },
  { id: 'files', label: 'الملفات', category: 'productivity', bg: 'linear-gradient(135deg,#d97706,#f59e0b)', icon: <Folder className="w-5 h-5 text-white" />, pinned: true },
  { id: 'clock', label: 'الساعة', category: 'tools', bg: 'linear-gradient(135deg,#1e293b,#334155)', icon: <Clock className="w-5 h-5 text-white" />, pinned: true },
  { id: 'games', label: 'الألعاب', category: 'games', bg: 'linear-gradient(135deg,#2563eb,#06b6d4)', icon: <Gamepad2 className="w-5 h-5 text-white" />, pinned: true },
  { id: 'podcasts', label: 'بودكاست', category: 'media', bg: 'linear-gradient(135deg,#475569,#334155)', icon: <Headphones className="w-5 h-5 text-white" />, pinned: true },
  { id: 'tools', label: 'الأدوات', category: 'tools', bg: 'linear-gradient(135deg,#0284c7,#0369a1)', icon: <Wrench className="w-5 h-5 text-white" />, pinned: true },
  { id: 'device', label: 'النظام', category: 'system', bg: 'linear-gradient(135deg,#0f766e,#115e59)', icon: <Smartphone className="w-5 h-5 text-white" />, pinned: true },
];

const DEFAULT_CATEGORY_LABELS: Record<CategoryKey, string> = {
  social: 'التواصل الاجتماعي',
  games: 'الألعاب',
  tools: 'الأدوات',
  media: 'الوسائط',
  productivity: 'الإنتاجية',
  system: 'النظام',
};

const CATEGORY_ORDER: CategoryKey[] = [
  'social',
  'games',
  'tools',
  'media',
  'productivity',
  'system',
];

const SHAPE_LABELS: { id: IconShape; label: string }[] = [
  { id: 'squircle', label: 'مربع ناعم (فلوينت)' },
  { id: 'system', label: 'افتراضي النظام' },
  { id: 'circle', label: 'دائري' },
  { id: 'rounded', label: 'مربع بحواف' },
  { id: 'teardrop', label: 'دمعة' },
  { id: 'hexagon', label: 'سداسي' },
];

function getIconStyle(shape: IconShape, radiusPct: number): React.CSSProperties {
  const pct = Math.max(0, Math.min(50, radiusPct));
  switch (shape) {
    case 'circle':
      return { borderRadius: '50%' };
    case 'rounded':
      return { borderRadius: `${pct}%` };
    case 'teardrop': {
      const round = Math.max(28, pct);
      const sharp = Math.min(14, pct * 0.35);
      return { borderRadius: `${round}% ${round}% ${sharp}% ${round}%` };
    }
    case 'hexagon':
      return {
        clipPath: 'polygon(50% 2%, 95% 26%, 95% 74%, 50% 98%, 5% 74%, 5% 26%)',
      };
    case 'system':
      return { borderRadius: '18%' };
    case 'squircle':
    default:
      return { borderRadius: `${Math.min(44, Math.max(18, pct * 1.15))}%` };
  }
}

function safeEvalMath(expr: string): string | null {
  const s = expr.replace(/\s+/g, '').replace(/×/g, '*').replace(/÷/g, '/');
  if (!/^[0-9.+\-*/()]+$/.test(s) || s.length < 3) return null;
  let pos = -1;
  let ch = -1;
  const next = () => {
    pos += 1;
    ch = pos < s.length ? s.charCodeAt(pos) : -1;
  };
  const eat = (c: number) => {
    while (ch === 32) next();
    if (ch === c) {
      next();
      return true;
    }
    return false;
  };
  const parseExpr = (): number => {
    let x = parseTerm();
    for (;;) {
      if (eat(43)) x += parseTerm();
      else if (eat(45)) x -= parseTerm();
      else return x;
    }
  };
  const parseTerm = (): number => {
    let x = parseFactor();
    for (;;) {
      if (eat(42)) x *= parseFactor();
      else if (eat(47)) {
        const d = parseFactor();
        if (d === 0) throw new Error('div0');
        x /= d;
      } else return x;
    }
  };
  const parseFactor = (): number => {
    if (eat(43)) return parseFactor();
    if (eat(45)) return -parseFactor();
    let x = 0;
    const start = pos;
    if (eat(40)) {
      x = parseExpr();
      if (!eat(41)) throw new Error('paren');
    } else if ((ch >= 48 && ch <= 57) || ch === 46) {
      while ((ch >= 48 && ch <= 57) || ch === 46) next();
      x = parseFloat(s.slice(start, pos));
    } else {
      throw new Error('unexpected');
    }
    return x;
  };
  try {
    next();
    const res = parseExpr();
    if (pos < s.length || !Number.isFinite(res)) return null;
    return Number.isInteger(res) ? String(res) : res.toFixed(4).replace(/\.?0+$/, '');
  } catch {
    return null;
  }
}

interface LauncherPhonePreviewProps {
  legacyBugMode: boolean;
}

type SettingsSheetKey = 'home' | 'theme' | 'drawer' | 'perf' | 'backup' | 'about' | null;

export const LauncherPhonePreview: React.FC<LauncherPhonePreviewProps> = ({
  legacyBugMode,
}) => {
  const [theme, setTheme] = useState<LauncherTheme>('dark');
  const [shape, setShape] = useState<IconShape>('squircle');
  const [cornerRadius, setCornerRadius] = useState<number>(24);
  const [homeCols, setHomeCols] = useState<number>(4);
  const [showLabels, setShowLabels] = useState<boolean>(true);
  const [showSearchBar, setShowSearchBar] = useState<boolean>(true);
  const [layoutLocked, setLayoutLocked] = useState<boolean>(false);
  const [drawerStyle, setDrawerStyle] = useState<'grid' | 'list'>('grid');
  const [reducedAnim, setReducedAnim] = useState<boolean>(false);
  const [feedEnabled, setFeedEnabled] = useState<boolean>(true);

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [drawerPage, setDrawerPage] = useState<0 | 1>(0); // 0 = All Apps, 1 = Smart Categories
  const [drawerDragY, setDrawerDragY] = useState(0);
  const [drawerDragX, setDrawerDragX] = useState(0);
  const [isDraggingDrawerY, setIsDraggingDrawerY] = useState(false);
  const [isDraggingDrawerX, setIsDraggingDrawerX] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);

  const [settingsOpen, setSettingsOpen] = useState(false);
  const [activeSheet, setActiveSheet] = useState<SettingsSheetKey>(null);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [toast, setToast] = useState<string | null>(null);

  // Per-app custom edits (label + custom gallery icon data URL) + custom category names/overrides
  const [customLabels, setCustomLabels] = useState<Record<string, string>>({});
  const [customIcons, setCustomIcons] = useState<Record<string, string>>({});
  const [customCatNames, setCustomCatNames] = useState<Record<string, string>>({});
  const [catOverrides, setCatOverrides] = useState<Record<string, CategoryKey>>({});
  const [editingApp, setEditingApp] = useState<PreviewApp | null>(null);
  const [editLabelDraft, setEditLabelDraft] = useState('');
  const [renamingCat, setRenamingCat] = useState<CategoryKey | null>(null);
  const [catNameDraft, setCatNameDraft] = useState('');
  const [activeAlpha, setActiveAlpha] = useState<string | null>(null);
  const alphaTimerRef = useRef<number | null>(null);
  const alphaStripRef = useRef<HTMLDivElement>(null);
  const appTileRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const fileInputRef = useRef<HTMLInputElement>(null);

  const homeSwipeRef = useRef<{ active: boolean; startX: number; startY: number }>({
    active: false,
    startX: 0,
    startY: 0,
  });
  const drawerSwipeRef = useRef<{
    active: boolean;
    startX: number;
    startY: number;
    lastX: number;
    lastTime: number;
    vx: number;
    axis: 'none' | 'x' | 'y_dismiss' | 'y_scroll';
  }>({ active: false, startX: 0, startY: 0, lastX: 0, lastTime: 0, vx: 0, axis: 'none' });
  const alphaScrubbingRef = useRef(false);
  const drawerScrollRef = useRef<HTMLDivElement>(null);
  const categoriesScrollRef = useRef<HTMLDivElement>(null);
  const appHoldTimerRef = useRef<number | null>(null);

  // Live 12-hour clock update
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), 10000);
    return () => window.clearInterval(id);
  }, []);

  // Search pill drag state
  const screenRef = useRef<HTMLDivElement>(null);
  const pillRef = useRef<HTMLDivElement>(null);
  const [pillPos, setPillPos] = useState<{ x: number; y: number }>(() => {
    try {
      const saved = localStorage.getItem('suprnova_pill_pos');
      if (saved) return JSON.parse(saved);
    } catch {
      // ignore
    }
    return { x: 0, y: 0 };
  });
  const [isHolding, setIsHolding] = useState(false);
  const [isDragArmed, setIsDragArmed] = useState(false);
  const dragTimerRef = useRef<number | null>(null);
  const lastPillDragEndRef = useRef<number>(0);
  const pointerStateRef = useRef({
    active: false,
    startX: 0,
    startY: 0,
    originX: 0,
    originY: 0,
    movedBeforeArm: false,
    armed: false,
  });

  const showToast = (msg: string) => {
    setToast(msg);
    window.setTimeout(() => {
      setToast((prev) => (prev === msg ? null : prev));
    }, 1800);
  };

  const getAppLabel = (app: PreviewApp) => customLabels[app.id] || app.label;
  const getCatLabel = (key: CategoryKey) => customCatNames[key] || DEFAULT_CATEGORY_LABELS[key];

  const openAppEdit = (app: PreviewApp) => {
    setEditingApp(app);
    setEditLabelDraft(getAppLabel(app));
  };

  const handleCustomIconPick = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (!editingApp || !e.target.files || !e.target.files[0]) return;
    const reader = new FileReader();
    const targetId = editingApp.id;
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setCustomIcons((prev) => ({ ...prev, [targetId]: reader.result as string }));
        showToast('تم تحديث الأيقونة من المعرض');
      }
    };
    reader.readAsDataURL(e.target.files[0]);
    e.target.value = '';
  };

  const startAppLongPress = (app: PreviewApp) => {
    if (appHoldTimerRef.current) window.clearTimeout(appHoldTimerRef.current);
    appHoldTimerRef.current = window.setTimeout(() => {
      if (navigator.vibrate) navigator.vibrate(20);
      openAppEdit(app);
    }, 520);
  };

  const cancelAppLongPress = () => {
    if (appHoldTimerRef.current) {
      window.clearTimeout(appHoldTimerRef.current);
      appHoldTimerRef.current = null;
    }
  };

  const resetPillPosition = () => {
    setPillPos({ x: 0, y: 0 });
    try {
      localStorage.removeItem('suprnova_pill_pos');
    } catch {
      // ignore
    }
    showToast('تمت إعادة تعيين مكان شريط البحث');
  };

  const clampPos = (x: number, y: number) => {
    const screen = screenRef.current;
    const pill = pillRef.current;
    if (!screen || !pill) return { x, y };
    const maxDx = (screen.clientWidth - pill.offsetWidth) / 2 - 12;
    const maxUp = -(screen.clientHeight - 230);
    const maxDown = 12;
    return {
      x: Math.max(-maxDx, Math.min(maxDx, x)),
      y: Math.max(maxUp, Math.min(maxDown, y)),
    };
  };

  const clearHoldTimer = () => {
    if (dragTimerRef.current !== null) {
      window.clearTimeout(dragTimerRef.current);
      dragTimerRef.current = null;
    }
  };

  const handlePillPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    e.stopPropagation();
    e.currentTarget.setPointerCapture(e.pointerId);
    homeSwipeRef.current.active = false;
    pointerStateRef.current = {
      active: true,
      startX: e.clientX,
      startY: e.clientY,
      originX: pillPos.x,
      originY: pillPos.y,
      movedBeforeArm: false,
      armed: legacyBugMode && !layoutLocked,
    };

    if (legacyBugMode) {
      setIsDragArmed(false);
      setIsHolding(false);
      return;
    }

    setIsHolding(true);
    clearHoldTimer();
    dragTimerRef.current = window.setTimeout(() => {
      if (pointerStateRef.current.active && !pointerStateRef.current.movedBeforeArm) {
        if (layoutLocked) {
          pointerStateRef.current.movedBeforeArm = true;
          setIsHolding(false);
          showToast('تخطيط الشاشة الرئيسية مقفل');
          return;
        }
        pointerStateRef.current.armed = true;
        setIsDragArmed(true);
        setIsHolding(false);
        if (navigator.vibrate) navigator.vibrate(25);
        showToast('وضع التحريك مفعل — اسحب الشريط الآن');
      }
    }, 450);
  };

  const handlePillPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    e.stopPropagation();
    const st = pointerStateRef.current;
    if (!st.active) return;
    const dx = e.clientX - st.startX;
    const dy = e.clientY - st.startY;
    const dist = Math.hypot(dx, dy);

    if (legacyBugMode) {
      if (layoutLocked) return;
      if (dist > 4) {
        st.movedBeforeArm = true;
        setPillPos(clampPos(st.originX + dx, st.originY + dy));
      }
      return;
    }

    if (!st.armed) {
      if (dist > 8) {
        st.movedBeforeArm = true;
        clearHoldTimer();
        setIsHolding(false);
      }
      return;
    }

    setPillPos(clampPos(st.originX + dx, st.originY + dy));
  };

  const handlePillPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    e.stopPropagation();
    const st = pointerStateRef.current;
    homeSwipeRef.current.active = false;
    clearHoldTimer();
    setIsHolding(false);
    setIsDragArmed(false);

    if (!st.active) return;
    st.active = false;

    if (st.armed && !legacyBugMode) {
      lastPillDragEndRef.current = Date.now();
      try {
        localStorage.setItem('suprnova_pill_pos', JSON.stringify(pillPos));
      } catch {
        // ignore
      }
      showToast('تم حفظ مكان شريط البحث');
    } else if (st.movedBeforeArm) {
      lastPillDragEndRef.current = Date.now();
      if (legacyBugMode) {
        showToast('تحرك بالخطأ عند اللمس (الخلل القديم)');
      }
    } else if (!st.movedBeforeArm) {
      setSearchOpen(true);
      setSearchQuery('');
    }
  };

  const iconStyle = useMemo(() => getIconStyle(shape, cornerRadius), [shape, cornerRadius]);
  const pinnedApps = SAMPLE_APPS.filter((a) => a.pinned);
  const dockApps = SAMPLE_APPS.filter((a) => a.dock);

  const groupedCategories = useMemo(() => {
    const map: Record<CategoryKey, PreviewApp[]> = {
      social: [],
      games: [],
      tools: [],
      media: [],
      productivity: [],
      system: [],
    };
    for (const app of SAMPLE_APPS) {
      const cat = catOverrides[app.id] || app.category;
      map[cat].push(app);
    }
    return CATEGORY_ORDER.map((k) => [k, map[k]] as [CategoryKey, PreviewApp[]]).filter(
      ([, list]) => list.length > 0
    );
  }, [catOverrides]);

  const sortedDrawerApps = useMemo(
    () =>
      [...SAMPLE_APPS].sort((a, b) =>
        (customLabels[a.id] || a.label).localeCompare(customLabels[b.id] || b.label, 'ar')
      ),
    [customLabels]
  );

  const alphaIndex = useMemo(() => {
    const entries: { letter: string; appId: string }[] = [];
    const seen = new Set<string>();
    for (const app of sortedDrawerApps) {
      const lbl = (customLabels[app.id] || app.label).trim();
      const first = lbl ? lbl[0].toUpperCase() : '#';
      if (!seen.has(first)) {
        seen.add(first);
        entries.push({ letter: first, appId: app.id });
      }
    }
    return entries;
  }, [sortedDrawerApps, customLabels]);

  const jumpToAlpha = (clientY: number) => {
    const strip = alphaStripRef.current;
    if (!strip || alphaIndex.length === 0) return;
    const rect = strip.getBoundingClientRect();
    const relY = Math.max(0, Math.min(rect.height - 1, clientY - rect.top));
    const idx = Math.min(alphaIndex.length - 1, Math.floor((relY / rect.height) * alphaIndex.length));
    const item = alphaIndex[idx];
    setActiveAlpha(item.letter);
    const el = appTileRefs.current[item.appId];
    if (el && drawerScrollRef.current) {
      el.scrollIntoView({ block: 'start', behavior: 'smooth' });
    }
    if (alphaTimerRef.current) window.clearTimeout(alphaTimerRef.current);
  };

  const clearAlphaBubble = () => {
    if (alphaTimerRef.current) window.clearTimeout(alphaTimerRef.current);
    alphaTimerRef.current = window.setTimeout(() => setActiveAlpha(null), 320);
  };

  const mathResult = safeEvalMath(searchQuery);
  const searchResults = searchQuery.trim()
    ? SAMPLE_APPS.filter((a) =>
        getAppLabel(a).toLowerCase().includes(searchQuery.trim().toLowerCase())
      )
    : [];

  // 12-Hour Clock Format with AM/PM (ص/م)
  const rawHours = now.getHours();
  const hours12 = rawHours % 12 || 12;
  const mins = String(now.getMinutes()).padStart(2, '0');
  const ampm = rawHours >= 12 ? 'م' : 'ص';
  const dateLabel = now.toLocaleDateString('ar-EG', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });

  const renderAppIcon = (app: PreviewApp, sizeClass = 'w-12 h-12') => {
    const customImg = customIcons[app.id];
    return (
      <div
        style={{ background: customImg ? '#0f172a' : app.bg, ...iconStyle }}
        className={`${sizeClass} relative flex items-center justify-center shrink-0 overflow-hidden transition-transform duration-150 group-hover:scale-105 shadow-md`}
      >
        {customImg ? (
          <img src={customImg} alt={getAppLabel(app)} className="w-full h-full object-cover" />
        ) : (
          app.icon
        )}
      </div>
    );
  };

  // Full fade-out of ALL Home elements when App Drawer opens (1:1 synced with swipe-to-dismiss)
  const dragRatio = drawerOpen ? Math.min(1, Math.max(0, drawerDragY) / 240) : 1;
  const homeOpacity = drawerOpen ? dragRatio : 1;
  const homeScale = drawerOpen ? 0.96 + 0.04 * dragRatio : 1;
  const springTransition = reducedAnim
    ? 'none'
    : 'transform 250ms cubic-bezier(0.22, 1, 0.36, 1), opacity 250ms cubic-bezier(0.22, 1, 0.36, 1)';

  const isPillInteractionLocked = () =>
    pointerStateRef.current.active || Date.now() - lastPillDragEndRef.current < 300;

  const handleHomePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (isPillInteractionLocked()) return;
    if (pillRef.current && pillRef.current.contains(e.target as Node)) return;
    homeSwipeRef.current = { active: true, startX: e.clientX, startY: e.clientY };
  };

  const handleHomePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    cancelAppLongPress();
    if (isPillInteractionLocked()) {
      homeSwipeRef.current.active = false;
      return;
    }
    if (!homeSwipeRef.current.active) return;
    const dx = e.clientX - homeSwipeRef.current.startX;
    const dy = e.clientY - homeSwipeRef.current.startY;
    homeSwipeRef.current.active = false;
    if (Math.abs(dy) > Math.abs(dx) * 1.2 && Math.abs(dy) > 32) {
      if (dy < 0) {
        setDrawerDragY(0);
        setDrawerDragX(0);
        setDrawerOpen(true);
      } else {
        setNotifOpen(true);
      }
    }
  };

  const handleDrawerPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (
      alphaScrubbingRef.current ||
      (alphaStripRef.current && alphaStripRef.current.contains(e.target as Node))
    ) {
      drawerSwipeRef.current.active = false;
      return;
    }
    const nowMs = performance.now();
    drawerSwipeRef.current = {
      active: true,
      startX: e.clientX,
      startY: e.clientY,
      lastX: e.clientX,
      lastTime: nowMs,
      vx: 0,
      axis: 'none',
    };
  };

  const handleDrawerPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (alphaScrubbingRef.current) return;
    const st = drawerSwipeRef.current;
    if (!st.active) return;
    const nowMs = performance.now();
    const dt = nowMs - st.lastTime;
    if (dt > 0) {
      const instVx = (e.clientX - st.lastX) / dt; // px/ms
      st.vx = st.vx * 0.4 + instVx * 0.6;
      st.lastX = e.clientX;
      st.lastTime = nowMs;
    }
    const dx = e.clientX - st.startX;
    const dy = e.clientY - st.startY;
    const adx = Math.abs(dx);
    const ady = Math.abs(dy);
    const activeScroller = drawerPage === 0 ? drawerScrollRef.current : categoriesScrollRef.current;
    const atTop = !activeScroller || activeScroller.scrollTop <= 0;

    if (st.axis === 'none') {
      if (adx > 8 && adx > ady * 1.15) {
        st.axis = 'x';
        setIsDraggingDrawerX(true);
      } else if (dy > 8 && dy > adx * 1.15 && atTop) {
        st.axis = 'y_dismiss';
        setIsDraggingDrawerY(true);
      } else if (ady > 8 && ady >= adx) {
        st.axis = 'y_scroll';
      }
    }

    if (st.axis === 'x') {
      cancelAppLongPress();
      const w = screenRef.current?.clientWidth || 316;
      if (drawerPage === 0) {
        setDrawerDragX(Math.max(0, Math.min(w, dx)));
      } else {
        setDrawerDragX(Math.min(0, Math.max(-w, dx)));
      }
    } else if (st.axis === 'y_dismiss' && dy > 0) {
      cancelAppLongPress();
      setDrawerDragY(dy);
    }
  };

  const handleDrawerPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    cancelAppLongPress();
    const st = drawerSwipeRef.current;
    if (!st.active) return;
    st.active = false;
    const dx = e.clientX - st.startX;
    const dy = e.clientY - st.startY;
    const w = screenRef.current?.clientWidth || 316;

    if (st.axis === 'x') {
      const threshold = w * 0.3;
      const flingRight = st.vx > 0.25 && dx > 16;
      const flingLeft = st.vx < -0.25 && dx < -16;
      setIsDraggingDrawerX(false);
      setDrawerDragX(0);
      if (drawerPage === 0 && (dx > threshold || flingRight)) {
        setDrawerPage(1);
        if (navigator.vibrate) navigator.vibrate(15);
      } else if (drawerPage === 1 && (dx < -threshold || flingLeft)) {
        setDrawerPage(0);
        if (navigator.vibrate) navigator.vibrate(15);
      }
    } else if (st.axis === 'y_dismiss') {
      setIsDraggingDrawerY(false);
      setDrawerDragY(0);
      if (dy > 64) {
        setDrawerOpen(false);
      }
    }
    st.axis = 'none';
    st.vx = 0;
  };

  const pageWidth = screenRef.current?.clientWidth || 316;
  const allAppsTranslateX =
    drawerPage === 0 ? drawerDragX : pageWidth + drawerDragX;
  const categoriesTranslateX =
    drawerPage === 0 ? -pageWidth + drawerDragX : drawerDragX;

  return (
    <div className="flex flex-col items-center">
      {/* Hidden Gallery Input for custom app icon upload */}
      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        onChange={handleCustomIconPick}
        className="hidden"
      />

      {/* Phone Outer Frame */}
      <div className="w-[336px] h-[676px] rounded-[42px] p-[10px] bg-[#16191f] shadow-[0_24px_60px_rgba(15,23,42,0.28)] select-none">
        <div
          ref={screenRef}
          className="relative w-full h-full rounded-[33px] overflow-hidden flex flex-col"
        >
          {/* Crisp clean wallpaper backdrop (remains 100% clear behind App Drawer!) */}
          <div
            aria-hidden="true"
            className="absolute inset-0"
            style={{
              background:
                'linear-gradient(180deg, #0b1623 0%, #122a40 34%, #1e4b66 54%, #2b6b7c 68%, #d49a6a 76%, #132c3d 80%, #091724 100%)',
            }}
          />
          <svg
            aria-hidden="true"
            viewBox="0 0 320 660"
            preserveAspectRatio="none"
            className="absolute inset-0 w-full h-full pointer-events-none"
          >
            <defs>
              <radialGradient id="horizonGlow" cx="52%" cy="68%" r="48%">
                <stop offset="0%" stopColor="#ffd7a1" stopOpacity="0.65" />
                <stop offset="55%" stopColor="#38bdf8" stopOpacity="0.16" />
                <stop offset="100%" stopColor="#0b1623" stopOpacity="0" />
              </radialGradient>
            </defs>
            <rect width="320" height="660" fill="url(#horizonGlow)" />
            <path
              d="M0 445 L42 404 L88 424 L132 372 L176 410 L228 364 L274 398 L320 380 L320 515 L0 515 Z"
              fill="#0d1e2c"
              fillOpacity="0.72"
            />
            <path
              d="M0 486 Q80 462 160 478 T320 468 L320 660 L0 660 Z"
              fill="#0a2232"
              fillOpacity="0.88"
            />
            <path
              d="M0 540 Q100 518 200 548 T320 536 L320 660 L0 660 Z"
              fill="#0f3d4e"
              fillOpacity="0.45"
            />
          </svg>

          {/* Status Bar */}
          <div className="relative z-10 flex items-center justify-between px-6 pt-3 pb-1 text-[11px] font-medium text-white/90 tabular-nums">
            <span>{hours12}:{mins} {ampm}</span>
            <div className="w-16 h-4 rounded-full bg-black/50" aria-hidden="true" />
            <span>84%</span>
          </div>

          {/* HOME LAYER: completely fades out to opacity 0 when App Drawer opens */}
          <div
            onPointerDown={handleHomePointerDown}
            onPointerUp={handleHomePointerUp}
            style={{
              transform: `scale(${homeScale})`,
              opacity: homeOpacity,
              pointerEvents: drawerOpen ? 'none' : 'auto',
              transition: isDraggingDrawerY ? 'none' : springTransition,
            }}
            className="relative z-10 flex-1 flex flex-col px-4 pt-3 pb-3 will-change-transform"
          >
            {/* 12-Hour Clock (Natural weight, tap opens default Clock / Alarm app) */}
            <div className="relative flex items-start justify-center pt-4 pb-4">
              <button
                type="button"
                onClick={() => {
                  if (isPillInteractionLocked()) return;
                  showToast('فتح تطبيق الساعة والمنبه الافتراضي');
                }}
                className="flex flex-col items-center cursor-pointer rounded-2xl px-4 py-1 hover:bg-white/10 transition-colors focus-visible:outline-none"
                title="اضغط لفتح الساعة والمنبه"
              >
                <div className="flex items-end gap-1.5" dir="ltr">
                  <span
                    className="text-[56px] leading-none text-white tabular-nums tracking-tight drop-shadow-[0_2px_10px_rgba(0,0,0,0.45)]"
                    style={{ fontWeight: 500, fontFamily: 'var(--font-display)' }}
                  >
                    {hours12}:{mins}
                  </span>
                  <span className="text-[15px] font-medium text-white/90 pb-1.5 drop-shadow-[0_1px_6px_rgba(0,0,0,0.45)]">
                    {ampm}
                  </span>
                </div>
                <span className="mt-1 text-[12px] font-medium text-white/90 drop-shadow-[0_1px_6px_rgba(0,0,0,0.45)]">
                  {dateLabel}
                </span>
              </button>
            </div>

            {/* Pinned Apps Grid (Settings icon + Pinned Apps) */}
            <div
              className="flex-1 grid gap-y-4 gap-x-2 content-start pt-3"
              style={{ gridTemplateColumns: `repeat(${homeCols}, minmax(0, 1fr))` }}
            >
              <button
                type="button"
                onClick={() => {
                  if (isPillInteractionLocked()) return;
                  setSettingsOpen(true);
                  setActiveSheet(null);
                }}
                className="group flex flex-col items-center gap-1.5 cursor-pointer focus-visible:outline-none"
                title="إعدادات Suprnova Launcher Lite"
              >
                {renderAppIcon(
                  {
                    id: 'launcher_settings',
                    label: 'الإعدادات',
                    category: 'system',
                    bg: 'linear-gradient(135deg,#0284c7,#38bdf8)',
                    icon: <Settings className="w-5 h-5 text-white" />,
                  },
                  'w-11 h-11'
                )}
                {showLabels && (
                  <span className="text-[11px] font-medium text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.75)] truncate max-w-full">
                    الإعدادات
                  </span>
                )}
              </button>

              {pinnedApps.map((app) => (
                <button
                  key={app.id}
                  type="button"
                  onPointerDown={() => startAppLongPress(app)}
                  onPointerUp={cancelAppLongPress}
                  onPointerLeave={cancelAppLongPress}
                  onContextMenu={(e) => {
                    e.preventDefault();
                    openAppEdit(app);
                  }}
                  onClick={() => {
                    if (isPillInteractionLocked()) return;
                    showToast(`فتح ${getAppLabel(app)}`);
                  }}
                  className="group flex flex-col items-center gap-1.5 cursor-pointer focus-visible:outline-none"
                  title="اضغط مطولاً أو كليك يمين للتعديل"
                >
                  {renderAppIcon(app, 'w-11 h-11')}
                  {showLabels && (
                    <span className="text-[11px] font-medium text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.75)] truncate max-w-full">
                      {getAppLabel(app)}
                    </span>
                  )}
                </button>
              ))}
            </div>

            {/* Search Pill (56dp full-width stadium pill aligned identically with Dock, zero horizontal offset) */}
            {showSearchBar && (
              <div className="relative flex justify-center my-2.5 z-20">
                <div
                  ref={pillRef}
                  role="button"
                  tabIndex={0}
                  onPointerDown={handlePillPointerDown}
                  onPointerMove={handlePillPointerMove}
                  onPointerUp={handlePillPointerUp}
                  onPointerCancel={handlePillPointerUp}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      setSearchOpen(true);
                    }
                  }}
                  style={{
                    transform: `translate3d(${pillPos.x}px, ${pillPos.y}px, 0) scale(${
                      isDragArmed ? 1.04 : isHolding ? 0.98 : 1
                    })`,
                    touchAction: 'none',
                  }}
                  dir="ltr"
                  className={`relative w-full h-[56px] rounded-full px-5 flex items-center justify-center backdrop-blur-xl transition-[box-shadow,background-color] duration-150 cursor-pointer bg-[#12161E]/68 text-white/95 ${
                    isDragArmed
                      ? 'ring-2 ring-[#38bdf8] shadow-[0_12px_28px_rgba(56,189,248,0.35)]'
                      : ''
                  }`}
                >
                  {isDragArmed ? (
                    <span className="text-[14px] font-medium">اسحب لتغيير المكان</span>
                  ) : (
                    <span className="text-[17px] tracking-[0.01em] leading-none">
                      <span className="font-bold">supr</span>{' '}
                      <span className="font-normal">search</span>
                    </span>
                  )}
                  {layoutLocked && !isDragArmed && (
                    <Lock className="w-3.5 h-3.5 text-[#38bdf8] shrink-0 absolute right-4 opacity-90" />
                  )}
                </div>
              </div>
            )}

            {/* Floating Dock */}
            <div
              className={`flex items-center justify-between gap-2 px-3 py-2.5 rounded-[24px] backdrop-blur-xl border ${
                theme === 'light'
                  ? 'bg-white/75 border-white/60'
                  : 'bg-[#181A1F]/70 border-white/15'
              }`}
            >
              <div className="flex items-center justify-around flex-1 gap-1.5">
                {dockApps.map((app) => (
                  <button
                    key={app.id}
                    type="button"
                    onPointerDown={() => startAppLongPress(app)}
                    onPointerUp={cancelAppLongPress}
                    onPointerLeave={cancelAppLongPress}
                    onContextMenu={(e) => {
                      e.preventDefault();
                      openAppEdit(app);
                    }}
                    onClick={() => {
                      if (isPillInteractionLocked()) return;
                      showToast(`فتح ${getAppLabel(app)}`);
                    }}
                    className="group cursor-pointer focus-visible:outline-none"
                    title={`${getAppLabel(app)} — اضغط مطولاً للتعديل`}
                  >
                    {renderAppIcon(app, 'w-10 h-10')}
                  </button>
                ))}
              </div>
              <button
                type="button"
                onClick={() => {
                  setDrawerDragY(0);
                  setDrawerDragX(0);
                  setDrawerOpen(true);
                }}
                aria-label="فتح درج التطبيقات"
                className="w-10 h-10 rounded-xl flex items-center justify-center text-[#38bdf8] hover:bg-[#38bdf8]/15 transition-colors cursor-pointer shrink-0"
              >
                <Grid className="w-5 h-5" />
              </button>
            </div>
          </div>

          {/* CLEAN WALLPAPER APP DRAWER: ZERO top pills/tabs, transparent wallpaper backdrop, 250ms spring, 1:1 swipe down + swipe right for Categories */}
          <div
            aria-hidden={!drawerOpen}
            onPointerDown={handleDrawerPointerDown}
            onPointerMove={handleDrawerPointerMove}
            onPointerUp={handleDrawerPointerUp}
            onPointerCancel={handleDrawerPointerUp}
            style={{
              transform: drawerOpen
                ? `translate3d(0, ${drawerDragY}px, 0)`
                : 'translate3d(0, 105%, 0)',
              pointerEvents: drawerOpen ? 'auto' : 'none',
              transition: isDraggingDrawerY ? 'none' : springTransition,
              touchAction: 'none',
            }}
            className="absolute inset-x-0 bottom-0 top-8 z-30 flex flex-col bg-transparent will-change-transform"
          >
            {/* Horizontal Swipeable Pager (All Apps <-> Smart Categories) */}
            <div className="relative flex-1 overflow-hidden">
              {/* Page 0: All Apps + Fast Alphabet Scroller (kept mounted & GPU-composited) */}
              <div
                style={{
                  transform: `translate3d(${allAppsTranslateX}px, 0, 0)`,
                  transition: isDraggingDrawerX
                    ? 'none'
                    : reducedAnim
                      ? 'none'
                      : 'transform 220ms cubic-bezier(0.22, 1, 0.36, 1)',
                  backfaceVisibility: 'hidden',
                  contain: 'layout paint style',
                  pointerEvents: drawerPage === 0 ? 'auto' : 'none',
                }}
                className="absolute inset-0 will-change-transform"
              >
                <div
                  ref={drawerScrollRef}
                  className="w-full h-full overflow-y-auto ps-4 pe-7 pt-5 pb-4"
                >
                  {drawerStyle === 'grid' ? (
                    <div className="grid grid-cols-4 gap-x-2 gap-y-5">
                      {sortedDrawerApps.map((app) => (
                        <button
                          key={app.id}
                          ref={(el) => {
                            appTileRefs.current[app.id] = el;
                          }}
                          type="button"
                          onPointerDown={() => startAppLongPress(app)}
                          onPointerUp={cancelAppLongPress}
                          onPointerLeave={cancelAppLongPress}
                          onContextMenu={(e) => {
                            e.preventDefault();
                            openAppEdit(app);
                          }}
                          onClick={() => {
                            showToast(`فتح ${getAppLabel(app)}`);
                            setDrawerOpen(false);
                          }}
                          className="group flex flex-col items-center gap-1.5 cursor-pointer"
                        >
                          {renderAppIcon(app, 'w-11 h-11')}
                          <span className="text-[11px] font-medium text-white drop-shadow-[0_1px_5px_rgba(0,0,0,0.85)] truncate max-w-full">
                            {getAppLabel(app)}
                          </span>
                        </button>
                      ))}
                    </div>
                  ) : (
                    <div className="flex flex-col gap-1.5">
                      {sortedDrawerApps.map((app) => (
                        <button
                          key={app.id}
                          ref={(el) => {
                            appTileRefs.current[app.id] = el;
                          }}
                          type="button"
                          onClick={() => {
                            showToast(`فتح ${getAppLabel(app)}`);
                            setDrawerOpen(false);
                          }}
                          className="flex items-center gap-3 py-2 px-2 rounded-xl hover:bg-white/10 cursor-pointer text-right"
                        >
                          {renderAppIcon(app, 'w-9 h-9')}
                          <span className="text-[13px] font-medium text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.8)]">
                            {getAppLabel(app)}
                          </span>
                        </button>
                      ))}
                    </div>
                  )}
                </div>

                {/* Slim Fast Alphabet Scroller */}
                {alphaIndex.length > 1 && (
                  <div
                    ref={alphaStripRef}
                    onPointerDown={(e) => {
                      e.stopPropagation();
                      alphaScrubbingRef.current = true;
                      drawerSwipeRef.current.active = false;
                      e.currentTarget.setPointerCapture(e.pointerId);
                      jumpToAlpha(e.clientY);
                    }}
                    onPointerMove={(e) => {
                      if (!alphaScrubbingRef.current) return;
                      e.stopPropagation();
                      jumpToAlpha(e.clientY);
                    }}
                    onPointerUp={(e) => {
                      e.stopPropagation();
                      alphaScrubbingRef.current = false;
                      clearAlphaBubble();
                    }}
                    onPointerCancel={(e) => {
                      e.stopPropagation();
                      alphaScrubbingRef.current = false;
                      clearAlphaBubble();
                    }}
                    style={{ touchAction: 'none' }}
                    className="absolute left-1 top-1/2 -translate-y-1/2 z-10 w-5 py-2 flex flex-col items-center justify-center gap-1 rounded-full cursor-pointer select-none"
                  >
                    {alphaIndex.map((item) => (
                      <span
                        key={item.letter}
                        className={`text-[10px] leading-none font-bold drop-shadow-[0_1px_3px_rgba(0,0,0,0.9)] transition-colors ${
                          activeAlpha === item.letter ? 'text-[#38bdf8] scale-125' : 'text-white/80'
                        }`}
                      >
                        {item.letter}
                      </span>
                    ))}
                  </div>
                )}

                {/* Floating Letter Bubble */}
                {activeAlpha && (
                  <div className="pointer-events-none absolute inset-0 flex items-center justify-center z-20">
                    <div className="w-16 h-16 rounded-full bg-[#12161E]/85 border border-[#38bdf8]/50 backdrop-blur-md flex items-center justify-center text-[28px] font-bold text-[#38bdf8] shadow-xl">
                      {activeAlpha}
                    </div>
                  </div>
                )}
              </div>

              {/* Page 1: Smart Categories (OffscreenPageLimit = 1: pre-mounted & GPU-composited) */}
              <div
                ref={categoriesScrollRef}
                style={{
                  transform: `translate3d(${categoriesTranslateX}px, 0, 0)`,
                  transition: isDraggingDrawerX
                    ? 'none'
                    : reducedAnim
                      ? 'none'
                      : 'transform 220ms cubic-bezier(0.22, 1, 0.36, 1)',
                  backfaceVisibility: 'hidden',
                  contain: 'layout paint style',
                  pointerEvents: drawerPage === 1 ? 'auto' : 'none',
                }}
                className="absolute inset-0 overflow-y-auto px-3.5 pt-5 pb-4 will-change-transform"
              >
                <div className="grid grid-cols-2 gap-3">
                  {groupedCategories.map(([catKey, apps]) => (
                    <div
                      key={catKey}
                      className="rounded-[22px] p-3 border border-white/25 bg-[#151b26]/35 backdrop-blur-md"
                    >
                      <div className="flex items-center justify-between gap-1 mb-2">
                        <span className="text-[12px] font-bold text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.75)] truncate">
                          {getCatLabel(catKey)}
                        </span>
                        <button
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            setRenamingCat(catKey);
                            setCatNameDraft(getCatLabel(catKey));
                          }}
                          title="إعادة تسمية الفئة"
                          className="w-5 h-5 rounded-full flex items-center justify-center text-[#38bdf8] hover:bg-white/10 cursor-pointer shrink-0"
                        >
                          <Pencil className="w-3 h-3" />
                        </button>
                      </div>
                      <div className="grid grid-cols-2 gap-2 place-items-center">
                        {apps.slice(0, 4).map((app) => (
                          <button
                            key={app.id}
                            type="button"
                            onClick={() => {
                              showToast(`فتح ${getAppLabel(app)}`);
                              setDrawerOpen(false);
                            }}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              openAppEdit(app);
                            }}
                            className="cursor-pointer"
                          >
                            {renderAppIcon(app, 'w-9 h-9')}
                          </button>
                        ))}
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {/* Subtle 2-dot bottom page indicator ONLY */}
            <div className="h-7 flex items-center justify-center gap-1.5 mb-2">
              <button
                type="button"
                aria-label="كل التطبيقات"
                onClick={() => setDrawerPage(0)}
                className={`h-[5px] rounded-full transition-all duration-200 cursor-pointer ${
                  drawerPage === 0 ? 'w-4 bg-white' : 'w-[5px] bg-white/45'
                }`}
              />
              <button
                type="button"
                aria-label="الفئات"
                onClick={() => setDrawerPage(1)}
                className={`h-[5px] rounded-full transition-all duration-200 cursor-pointer ${
                  drawerPage === 1 ? 'w-4 bg-white' : 'w-[5px] bg-white/45'
                }`}
              />
            </div>
          </div>

          {/* Floating Edge-to-Edge Transparent System Gesture Pill */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute bottom-1.5 left-1/2 -translate-x-1/2 z-50 w-24 h-1 rounded-full bg-white/50"
          />

          {/* NOTIFICATION SHADE (Swipe Down on empty Home Screen) */}
          {notifOpen && (
            <div
              onClick={() => setNotifOpen(false)}
              className="absolute inset-0 z-40 bg-black/55 backdrop-blur-xl flex flex-col p-4 pt-10"
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className="flex flex-col gap-2.5 text-white"
              >
                <div className="flex items-center justify-between px-1 mb-1">
                  <span className="text-[14px] font-bold flex items-center gap-1.5">
                    <Bell className="w-4 h-4 text-[#38bdf8]" />
                    لوحة الإشعارات
                  </span>
                  <button
                    type="button"
                    onClick={() => setNotifOpen(false)}
                    className="w-7 h-7 rounded-full flex items-center justify-center bg-white/10 hover:bg-white/20 cursor-pointer"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>
                <div className="rounded-2xl bg-[#181c24]/90 border border-white/15 p-3">
                  <div className="text-[12px] font-bold text-[#38bdf8]">Suprnova Launcher Lite</div>
                  <div className="text-[11px] text-white/75 mt-0.5">
                    وضع الأداء الخفيف نشط — ذاكرة أيقونات موفّرة للرام والبطارية.
                  </div>
                </div>
                <div className="rounded-2xl bg-[#181c24]/80 border border-white/10 p-3">
                  <div className="text-[12px] font-semibold">الساعة</div>
                  <div className="text-[11px] text-white/65 mt-0.5">
                    لا توجد منبهات قادمة اليوم.
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* PER-APP CUSTOM EDIT DIALOG (Rename, Gallery Icon, Move Category) */}
          {editingApp && (
            <div
              onClick={() => setEditingApp(null)}
              className="absolute inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4"
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className="w-full rounded-[22px] p-4 bg-[#181c24] border border-white/15 text-[#f3f4f6] shadow-2xl space-y-3"
              >
                <div className="flex items-center justify-between">
                  <span className="text-[15px] font-bold">تعديل التطبيق</span>
                  <button
                    type="button"
                    onClick={() => setEditingApp(null)}
                    className="text-white/60 hover:text-white cursor-pointer"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                <div className="flex items-center gap-3">
                  {renderAppIcon(editingApp, 'w-12 h-12')}
                  <input
                    type="text"
                    value={editLabelDraft}
                    onChange={(e) => setEditLabelDraft(e.target.value)}
                    placeholder="اسم مخصص للتطبيق"
                    className="flex-1 bg-white/10 border border-white/15 rounded-xl px-3 py-2 text-[13px] outline-none"
                  />
                </div>

                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  className="w-full py-2 rounded-xl bg-[#38bdf8]/15 border border-[#38bdf8]/35 text-[#38bdf8] text-[12px] font-semibold hover:bg-[#38bdf8]/25 cursor-pointer"
                >
                  اختيار أيقونة من المعرض
                </button>

                <div>
                  <div className="text-[11px] text-white/60 mb-1">نقل إلى فئة</div>
                  <select
                    value={catOverrides[editingApp.id] || editingApp.category}
                    onChange={(e) => {
                      const nextCat = e.target.value as CategoryKey;
                      setCatOverrides((prev) => ({ ...prev, [editingApp.id]: nextCat }));
                      showToast(`تم النقل إلى ${getCatLabel(nextCat)}`);
                    }}
                    className="w-full py-2 px-2.5 rounded-xl bg-[#11151d] border border-white/15 text-[12px] outline-none"
                  >
                    {CATEGORY_ORDER.map((ck) => (
                      <option key={ck} value={ck}>
                        {getCatLabel(ck)}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="flex gap-2 pt-1">
                  <button
                    type="button"
                    onClick={() => {
                      const trimmed = editLabelDraft.trim();
                      setCustomLabels((prev) => {
                        const copy = { ...prev };
                        if (!trimmed) delete copy[editingApp.id];
                        else copy[editingApp.id] = trimmed;
                        return copy;
                      });
                      setEditingApp(null);
                      showToast('تم حفظ التعديلات');
                    }}
                    className="flex-1 py-2 rounded-xl bg-[#38bdf8] text-[#0c121a] text-[12px] font-bold cursor-pointer"
                  >
                    حفظ
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setCustomLabels((prev) => {
                        const c = { ...prev };
                        delete c[editingApp.id];
                        return c;
                      });
                      setCustomIcons((prev) => {
                        const c = { ...prev };
                        delete c[editingApp.id];
                        return c;
                      });
                      setEditingApp(null);
                      showToast('تمت استعادة الافتراضي');
                    }}
                    className="px-3 py-2 rounded-xl border border-white/15 text-[12px] cursor-pointer"
                  >
                    افتراضي
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* RENAME CATEGORY DIALOG */}
          {renamingCat && (
            <div
              onClick={() => setRenamingCat(null)}
              className="absolute inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4"
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className="w-full rounded-[22px] p-4 bg-[#181c24] border border-white/15 text-[#f3f4f6] shadow-2xl space-y-3"
              >
                <div className="text-[14px] font-bold">إعادة تسمية الفئة</div>
                <input
                  autoFocus
                  type="text"
                  value={catNameDraft}
                  onChange={(e) => setCatNameDraft(e.target.value)}
                  className="w-full bg-white/10 border border-white/15 rounded-xl px-3 py-2 text-[13px] outline-none"
                />
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      const next = catNameDraft.trim();
                      setCustomCatNames((prev) => {
                        const copy = { ...prev };
                        if (!next) delete copy[renamingCat];
                        else copy[renamingCat] = next;
                        return copy;
                      });
                      setRenamingCat(null);
                      showToast('تم تحديث اسم الفئة');
                    }}
                    className="flex-1 py-2 rounded-xl bg-[#38bdf8] text-[#0c121a] text-[12px] font-bold cursor-pointer"
                  >
                    حفظ
                  </button>
                  <button
                    type="button"
                    onClick={() => setRenamingCat(null)}
                    className="px-3 py-2 rounded-xl border border-white/15 text-[12px] cursor-pointer"
                  >
                    إلغاء
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* SUPR SEARCH DIALOG */}
          {searchOpen && (
            <div
              className="absolute inset-0 z-40 bg-black/45 backdrop-blur-sm flex items-start justify-center p-4 pt-20"
              onClick={() => setSearchOpen(false)}
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className="w-full rounded-[22px] p-4 bg-[#181c24]/95 border border-white/15 text-[#f3f4f6] shadow-2xl"
              >
                <div className="flex items-center gap-2 border border-white/15 rounded-full px-3 h-10 mb-3">
                  <Search className="w-4 h-4 opacity-70" />
                  <input
                    autoFocus
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="ابحث أو اكتب عملية حسابية (مثل 25*4)…"
                    className="w-full bg-transparent text-[13px] outline-none"
                  />
                  <button
                    type="button"
                    onClick={() => setSearchOpen(false)}
                    className="cursor-pointer opacity-70 hover:opacity-100"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>

                {mathResult !== null && (
                  <div className="px-3 py-2 mb-2 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] font-mono text-[16px] font-semibold tabular-nums">
                    = {mathResult}
                  </div>
                )}

                <div className="max-h-52 overflow-y-auto flex flex-col gap-1">
                  {searchQuery.trim() === '' ? (
                    <p className="text-[12px] opacity-65 text-center py-4">
                      جرّب كتابة: <span className="font-mono">25*4</span> أو اسم تطبيق مثل «الكاميرا»
                    </p>
                  ) : searchResults.length === 0 && mathResult === null ? (
                    <p className="text-[12px] opacity-65 text-center py-4">
                      لا توجد نتائج مطابقة
                    </p>
                  ) : (
                    searchResults.map((app) => (
                      <button
                        key={app.id}
                        type="button"
                        onClick={() => {
                          showToast(`فتح ${getAppLabel(app)}`);
                          setSearchOpen(false);
                        }}
                        className="flex items-center gap-3 p-2 rounded-xl hover:bg-white/10 cursor-pointer text-right"
                      >
                        {renderAppIcon(app, 'w-8 h-8')}
                        <span className="text-[13px] font-medium">{getAppLabel(app)}</span>
                      </button>
                    ))
                  )}
                </div>
              </div>
            </div>
          )}

          {/* DARK 2-COLUMN BENTO GRID SETTINGS UI + LIVE PREVIEW CARD */}
          {settingsOpen && (
            <div
              className={`absolute inset-0 z-40 flex flex-col text-[#f3f4f6] ${
                theme === 'amoled' ? 'bg-black' : 'bg-[#0f1218]'
              }`}
            >
              {/* Header */}
              <div className="flex items-center gap-2 px-3 pt-8 pb-2.5">
                <button
                  type="button"
                  onClick={() => {
                    if (activeSheet) setActiveSheet(null);
                    else setSettingsOpen(false);
                  }}
                  aria-label="رجوع"
                  className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-white/10 cursor-pointer"
                >
                  <ChevronRight className="w-5 h-5" />
                </button>
                <div>
                  <div className="text-[15px] font-bold leading-tight">Suprnova Launcher Lite</div>
                  <div className="text-[11px] text-[#9ca3af]">خصّص شاشتك الرئيسية الخفيفة</div>
                </div>
              </div>

              <div className="flex-1 overflow-y-auto px-3.5 pb-5 space-y-3">
                {/* Live Preview Card */}
                <button
                  type="button"
                  onClick={() => setActiveSheet('theme')}
                  className="w-full text-right rounded-[22px] p-3.5 bg-[#181c24] border border-white/15 cursor-pointer"
                >
                  <div className="flex items-center justify-between mb-1">
                    <span className="text-[13px] font-bold">معاينة حية</span>
                    <span className="text-[10px] text-[#38bdf8] bg-[#38bdf8]/15 px-2 py-0.5 rounded-lg">
                      {cornerRadius}%
                    </span>
                  </div>
                  <p className="text-[11px] text-[#9ca3af] mb-2.5">
                    تظهر تغييرات شكل الأيقونات مباشرة
                  </p>
                  <div
                    className="rounded-2xl py-3 px-2 flex items-center justify-around"
                    style={{
                      background:
                        'linear-gradient(180deg,#0e2235 0%,#1a435c 55%,#0b1926 100%)',
                    }}
                  >
                    {SAMPLE_APPS.slice(0, 4).map((a) => (
                      <div key={a.id}>{renderAppIcon(a, 'w-10 h-10')}</div>
                    ))}
                  </div>
                </button>

                {/* 2-Column Bento Grid Cards */}
                <div className="grid grid-cols-2 gap-2.5">
                  {/* Card 1: Home Screen + inline Layout Lock toggle */}
                  <div
                    onClick={() => setActiveSheet('home')}
                    className="rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col justify-between min-h-[128px]"
                  >
                    <div>
                      <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                        <Home className="w-4 h-4" />
                      </div>
                      <div className="text-[13px] font-bold">الشاشة الرئيسية</div>
                      <div className="text-[10px] text-[#9ca3af] mt-0.5">
                        الأعمدة والبحث وقفل التخطيط
                      </div>
                    </div>
                    <label
                      onClick={(e) => e.stopPropagation()}
                      className="flex items-center justify-between gap-1 mt-2 pt-2 border-t border-white/10 cursor-pointer"
                    >
                      <span className="text-[10px] text-[#38bdf8] font-medium truncate">
                        قفل التخطيط
                      </span>
                      <input
                        type="checkbox"
                        checked={layoutLocked}
                        onChange={(e) => setLayoutLocked(e.target.checked)}
                        className="accent-[#38bdf8] w-3.5 h-3.5"
                      />
                    </label>
                  </div>

                  {/* Card 2: Icons & Theme */}
                  <button
                    type="button"
                    onClick={() => setActiveSheet('theme')}
                    className="text-right rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col min-h-[128px]"
                  >
                    <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                      <Palette className="w-4 h-4" />
                    </div>
                    <div className="text-[13px] font-bold">الأيقونات والثيم</div>
                    <div className="text-[10px] text-[#9ca3af] mt-0.5">
                      الشكل، الاستدارة والوضع الداكن
                    </div>
                  </button>

                  {/* Card 3: App Drawer */}
                  <button
                    type="button"
                    onClick={() => setActiveSheet('drawer')}
                    className="text-right rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col min-h-[112px]"
                  >
                    <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                      <Grid className="w-4 h-4" />
                    </div>
                    <div className="text-[13px] font-bold">درج التطبيقات</div>
                    <div className="text-[10px] text-[#9ca3af] mt-0.5">
                      الشبكة، المخفية وكاش الأيقونات
                    </div>
                  </button>

                  {/* Card 4: Lite Performance */}
                  <button
                    type="button"
                    onClick={() => setActiveSheet('perf')}
                    className="text-right rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col min-h-[112px]"
                  >
                    <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                      <Zap className="w-4 h-4" />
                    </div>
                    <div className="text-[13px] font-bold">الأداء الخفيف</div>
                    <div className="text-[10px] text-[#9ca3af] mt-0.5">
                      توفير الرام والبطارية والخلاصة
                    </div>
                  </button>

                  {/* Card 5: Backup & System */}
                  <button
                    type="button"
                    onClick={() => setActiveSheet('backup')}
                    className="text-right rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col min-h-[112px]"
                  >
                    <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                      <Cloud className="w-4 h-4" />
                    </div>
                    <div className="text-[13px] font-bold">النظام والنسخ</div>
                    <div className="text-[10px] text-[#9ca3af] mt-0.5">
                      الافتراضي ونسخ JSON
                    </div>
                  </button>

                  {/* Card 6: About */}
                  <button
                    type="button"
                    onClick={() => setActiveSheet('about')}
                    className="text-right rounded-[22px] p-3 bg-[#181c24] border border-white/15 cursor-pointer flex flex-col min-h-[112px]"
                  >
                    <div className="w-9 h-9 rounded-xl bg-[#38bdf8]/15 text-[#38bdf8] flex items-center justify-center mb-2">
                      <Info className="w-4 h-4" />
                    </div>
                    <div className="text-[13px] font-bold">حول التطبيق</div>
                    <div className="text-[10px] text-[#9ca3af] mt-0.5">
                      Lite v2.5 · بدون نت
                    </div>
                  </button>
                </div>
              </div>

              {/* Active Bento Card Detail Modal */}
              {activeSheet && (
                <div
                  onClick={() => setActiveSheet(null)}
                  className="absolute inset-0 bg-black/60 backdrop-blur-sm flex items-end p-3"
                >
                  <div
                    onClick={(e) => e.stopPropagation()}
                    className="w-full rounded-[24px] bg-[#181c24] border border-white/15 p-4 space-y-3 text-[12px]"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-[14px] font-bold text-[#38bdf8]">
                        {activeSheet === 'home' && 'الشاشة الرئيسية'}
                        {activeSheet === 'theme' && 'الأيقونات والثيم'}
                        {activeSheet === 'drawer' && 'درج التطبيقات'}
                        {activeSheet === 'perf' && 'الأداء الخفيف'}
                        {activeSheet === 'backup' && 'النظام والنسخ'}
                        {activeSheet === 'about' && 'Suprnova Launcher Lite v2.5'}
                      </span>
                      <button
                        type="button"
                        onClick={() => setActiveSheet(null)}
                        className="text-white/60 hover:text-white cursor-pointer"
                      >
                        <X className="w-4 h-4" />
                      </button>
                    </div>

                    {activeSheet === 'home' && (
                      <div className="space-y-2.5">
                        <label className="flex items-center justify-between cursor-pointer">
                          <span>قفل تخطيط الشاشة الرئيسية</span>
                          <input
                            type="checkbox"
                            checked={layoutLocked}
                            onChange={(e) => setLayoutLocked(e.target.checked)}
                            className="accent-[#38bdf8]"
                          />
                        </label>
                        <div className="flex items-center justify-between">
                          <span>أعمدة الرئيسية</span>
                          <div className="flex gap-1">
                            {[3, 4, 5].map((c) => (
                              <button
                                key={c}
                                type="button"
                                onClick={() => setHomeCols(c)}
                                className={`w-7 h-7 rounded-lg font-mono cursor-pointer ${
                                  homeCols === c ? 'bg-[#38bdf8] text-[#0c121a] font-bold' : 'border border-white/15'
                                }`}
                              >
                                {c}
                              </button>
                            ))}
                          </div>
                        </div>
                        <label className="flex items-center justify-between cursor-pointer">
                          <span>إظهار أسماء التطبيقات</span>
                          <input
                            type="checkbox"
                            checked={showLabels}
                            onChange={(e) => setShowLabels(e.target.checked)}
                            className="accent-[#38bdf8]"
                          />
                        </label>
                        <label className="flex items-center justify-between cursor-pointer">
                          <span>إظهار شريط البحث</span>
                          <input
                            type="checkbox"
                            checked={showSearchBar}
                            onChange={(e) => setShowSearchBar(e.target.checked)}
                            className="accent-[#38bdf8]"
                          />
                        </label>
                        <button
                          type="button"
                          onClick={() => {
                            resetPillPosition();
                            setActiveSheet(null);
                          }}
                          className="w-full py-2 rounded-xl border border-white/15 text-[#38bdf8] cursor-pointer"
                        >
                          إعادة تعيين مكان شريط البحث
                        </button>
                      </div>
                    )}

                    {activeSheet === 'theme' && (
                      <div className="space-y-3">
                        <div className="grid grid-cols-3 gap-1.5">
                          {([
                            ['light', 'فاتح'],
                            ['dark', 'داكن'],
                            ['amoled', 'AMOLED'],
                          ] as [LauncherTheme, string][]).map(([val, lbl]) => (
                            <button
                              key={val}
                              type="button"
                              onClick={() => setTheme(val)}
                              className={`py-2 rounded-xl border cursor-pointer ${
                                theme === val
                                  ? 'bg-[#38bdf8] text-[#0c121a] font-bold border-[#38bdf8]'
                                  : 'border-white/15'
                              }`}
                            >
                              {lbl}
                            </button>
                          ))}
                        </div>
                        <select
                          value={shape}
                          onChange={(e) => setShape(e.target.value as IconShape)}
                          className="w-full py-2 px-2.5 rounded-xl border border-white/15 bg-[#11151d] outline-none"
                        >
                          {SHAPE_LABELS.map((sh) => (
                            <option key={sh.id} value={sh.id}>
                              {sh.label}
                            </option>
                          ))}
                        </select>
                        <div>
                          <div className="flex justify-between mb-1">
                            <span>استدارة الحواف</span>
                            <span className="font-mono text-[#38bdf8]">{cornerRadius}%</span>
                          </div>
                          <input
                            type="range"
                            min={0}
                            max={50}
                            value={cornerRadius}
                            onChange={(e) => setCornerRadius(Number(e.target.value))}
                            className="w-full accent-[#38bdf8]"
                          />
                        </div>
                      </div>
                    )}

                    {activeSheet === 'drawer' && (
                      <div className="space-y-2.5">
                        <div className="flex items-center justify-between">
                          <span>عرض درج التطبيقات</span>
                          <button
                            type="button"
                            onClick={() => setDrawerStyle((s) => (s === 'grid' ? 'list' : 'grid'))}
                            className="px-3 py-1 rounded-lg border border-white/15 text-[#38bdf8] cursor-pointer"
                          >
                            {drawerStyle === 'grid' ? 'شبكة' : 'قائمة'}
                          </button>
                        </div>
                        <button
                          type="button"
                          onClick={() => {
                            showToast('تم تفريغ كاش الأيقونات');
                            setActiveSheet(null);
                          }}
                          className="w-full py-2 rounded-xl border border-white/15 cursor-pointer"
                        >
                          تفريغ كاش الأيقونات
                        </button>
                      </div>
                    )}

                    {activeSheet === 'perf' && (
                      <div className="space-y-2.5">
                        <label className="flex items-center justify-between cursor-pointer">
                          <span>تقليل الحركات (توفير البطارية)</span>
                          <input
                            type="checkbox"
                            checked={reducedAnim}
                            onChange={(e) => setReducedAnim(e.target.checked)}
                            className="accent-[#38bdf8]"
                          />
                        </label>
                        <label className="flex items-center justify-between cursor-pointer">
                          <span>تفعيل الخلاصة السريعة (بدون نت)</span>
                          <input
                            type="checkbox"
                            checked={feedEnabled}
                            onChange={(e) => setFeedEnabled(e.target.checked)}
                            className="accent-[#38bdf8]"
                          />
                        </label>
                        <div className="text-[11px] text-[#38bdf8] bg-[#38bdf8]/10 px-3 py-2 rounded-xl">
                          كاش الأيقونات مضبوط على 112px وحد أقصى 10MB لخفة فائقة على الرام.
                        </div>
                      </div>
                    )}

                    {activeSheet === 'backup' && (
                      <div className="space-y-2">
                        <button
                          type="button"
                          onClick={() => {
                            showToast('تم حفظ النسخة الاحتياطية (JSON)');
                            setActiveSheet(null);
                          }}
                          className="w-full py-2 rounded-xl border border-white/15 cursor-pointer"
                        >
                          تصدير نسخة احتياطية (JSON)
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            showToast('استعادة إعدادات النظام');
                            setActiveSheet(null);
                          }}
                          className="w-full py-2 rounded-xl border border-white/15 cursor-pointer"
                        >
                          تعيين كلانشر افتراضي
                        </button>
                      </div>
                    )}

                    {activeSheet === 'about' && (
                      <p className="text-[12px] text-[#9ca3af] leading-relaxed">
                        Suprnova Launcher Lite v2.5 — بدون نت، بدون إعلانات، أندرويد 7 إلى 16.
                        <br />© 2026 Bassem@Gabber — جميع الحقوق محفوظة.
                      </p>
                    )}
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Toast Feedback inside phone */}
          {toast && (
            <div className="absolute bottom-20 left-1/2 -translate-x-1/2 z-50 px-3.5 py-1.5 rounded-full bg-black/80 text-white text-[11px] font-medium whitespace-nowrap shadow-lg pointer-events-none">
              {toast}
            </div>
          )}
        </div>
      </div>

      {/* Helper caption under phone */}
      <p className="mt-4 text-[12px] text-[#526071] text-center max-w-[320px] leading-relaxed">
        اسحب لأعلى لدرج شفاف بدون تبويبات • اسحب لليمين للفئات • اسحب لأسفل على الرئيسية للإشعارات • اضغط مطولاً على أي تطبيق للتعديل
      </p>
    </div>
  );
};
