import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Camera,
  ChevronRight,
  Clock,
  Compass,
  Folder,
  Gamepad2,
  Grid,
  Headphones,
  MessageCircle,
  Music,
  Phone,
  Search,
  Settings,
  Smartphone,
  Trash2,
  Video,
  Wrench,
  X,
} from 'lucide-react';

export type LauncherTheme = 'light' | 'dark' | 'amoled';
export type IconShape =
  | 'squircle'
  | 'circle'
  | 'rounded'
  | 'teardrop'
  | 'hexagon'
  | 'system';

interface PreviewApp {
  id: string;
  label: string;
  category: 'social' | 'tools' | 'entertainment' | 'photography' | 'games';
  bg: string;
  icon: React.ReactNode;
  pinned?: boolean;
  dock?: boolean;
}

const SAMPLE_APPS: PreviewApp[] = [
  { id: 'phone', label: 'الهاتف', category: 'social', bg: 'linear-gradient(135deg,#0f9d58,#1e8e3e)', icon: <Phone className="w-5 h-5 text-white" />, dock: true },
  { id: 'messages', label: 'الرسائل', category: 'social', bg: 'linear-gradient(135deg,#0078d4,#2b88d8)', icon: <MessageCircle className="w-5 h-5 text-white" />, dock: true },
  { id: 'camera', label: 'الكاميرا', category: 'photography', bg: 'linear-gradient(135deg,#334155,#64748b)', icon: <Camera className="w-5 h-5 text-white" />, dock: true },
  { id: 'browser', label: 'المتصفح', category: 'tools', bg: 'linear-gradient(135deg,#0ea5e9,#0284c7)', icon: <Compass className="w-5 h-5 text-white" />, dock: true },
  { id: 'youtube', label: 'يوتيوب', category: 'entertainment', bg: 'linear-gradient(135deg,#dc2626,#ef4444)', icon: <Video className="w-5 h-5 text-white" />, pinned: true },
  { id: 'music', label: 'موسيقى', category: 'entertainment', bg: 'linear-gradient(135deg,#0d9488,#14b8a6)', icon: <Music className="w-5 h-5 text-white" />, pinned: true },
  { id: 'files', label: 'الملفات', category: 'tools', bg: 'linear-gradient(135deg,#d97706,#f59e0b)', icon: <Folder className="w-5 h-5 text-white" />, pinned: true },
  { id: 'clock', label: 'الساعة', category: 'tools', bg: 'linear-gradient(135deg,#1e293b,#334155)', icon: <Clock className="w-5 h-5 text-white" />, pinned: true },
  { id: 'games', label: 'الألعاب', category: 'games', bg: 'linear-gradient(135deg,#2563eb,#06b6d4)', icon: <Gamepad2 className="w-5 h-5 text-white" />, pinned: true },
  { id: 'podcasts', label: 'بودكاست', category: 'entertainment', bg: 'linear-gradient(135deg,#475569,#334155)', icon: <Headphones className="w-5 h-5 text-white" />, pinned: true },
  { id: 'tools', label: 'الأدوات', category: 'tools', bg: 'linear-gradient(135deg,#0284c7,#0369a1)', icon: <Wrench className="w-5 h-5 text-white" />, pinned: true },
  { id: 'phone_info', label: 'الجهاز', category: 'tools', bg: 'linear-gradient(135deg,#0f766e,#115e59)', icon: <Smartphone className="w-5 h-5 text-white" />, pinned: true },
];

const CATEGORY_LABELS: Record<PreviewApp['category'], string> = {
  social: 'اجتماعي',
  tools: 'الأدوات',
  entertainment: 'الترفيه',
  photography: 'التصوير',
  games: 'الألعاب',
};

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

export const LauncherPhonePreview: React.FC<LauncherPhonePreviewProps> = ({
  legacyBugMode,
}) => {
  const [theme, setTheme] = useState<LauncherTheme>('dark');
  const [shape, setShape] = useState<IconShape>('squircle');
  const [cornerRadius, setCornerRadius] = useState<number>(24);
  const [homeCols, setHomeCols] = useState<number>(4);
  const [showLabels, setShowLabels] = useState<boolean>(true);
  const [showSearchBar, setShowSearchBar] = useState<boolean>(true);
  const [feedEnabled, setFeedEnabled] = useState<boolean>(true);
  const [drawerStyle, setDrawerStyle] = useState<'grid' | 'list'>('grid');

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [drawerDragY, setDrawerDragY] = useState(0);
  const [isDraggingDrawer, setIsDraggingDrawer] = useState(false);
  const homeSwipeRef = useRef<{ active: boolean; startY: number }>({ active: false, startY: 0 });
  const drawerSwipeRef = useRef<{ active: boolean; startY: number; dragging: boolean }>({
    active: false,
    startY: 0,
    dragging: false,
  });
  const drawerScrollRef = useRef<HTMLDivElement>(null);
  const [drawerTab, setDrawerTab] = useState<'all' | 'categories'>('all');
  const [drawerQuery, setDrawerQuery] = useState('');
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [glanceOpen, setGlanceOpen] = useState(false);
  const [notes, setNotes] = useState<string[]>([
    'مراجعة تصميم المجلدات الزجاجية',
    'تجربة الضغط المطول على شريط البحث',
  ]);
  const [newNote, setNewNote] = useState('');
  const [toast, setToast] = useState<string | null>(null);

  // Clock live update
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
    e.currentTarget.setPointerCapture(e.pointerId);
    pointerStateRef.current = {
      active: true,
      startX: e.clientX,
      startY: e.clientY,
      originX: pillPos.x,
      originY: pillPos.y,
      movedBeforeArm: false,
      armed: legacyBugMode,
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
        pointerStateRef.current.armed = true;
        setIsDragArmed(true);
        setIsHolding(false);
        if (navigator.vibrate) {
          navigator.vibrate(25);
        }
        showToast('وضع التحريك مفعل — اسحب الشريط الآن');
      }
    }, 450);
  };

  const handlePillPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const st = pointerStateRef.current;
    if (!st.active) return;
    const dx = e.clientX - st.startX;
    const dy = e.clientY - st.startY;
    const dist = Math.hypot(dx, dy);

    if (legacyBugMode) {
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

  const handlePillPointerUp = () => {
    const st = pointerStateRef.current;
    clearHoldTimer();
    setIsHolding(false);
    setIsDragArmed(false);

    if (!st.active) return;
    st.active = false;

    if (st.armed && !legacyBugMode) {
      try {
        localStorage.setItem('suprnova_pill_pos', JSON.stringify(pillPos));
      } catch {
        // ignore
      }
      showToast('تم حفظ مكان شريط البحث');
    } else if (legacyBugMode && st.movedBeforeArm) {
      showToast('تحرك بالخطأ عند اللمس (الخلل القديم)');
    } else if (!st.movedBeforeArm) {
      setSearchOpen(true);
      setSearchQuery('');
    }
  };

  const iconStyle = useMemo(() => getIconStyle(shape, cornerRadius), [shape, cornerRadius]);
  const isLight = theme === 'light';
  const drawerBgClass =
    theme === 'light'
      ? 'bg-[#F6F9FC]/55 text-[#1B1B1F] border-white/60'
      : theme === 'amoled'
      ? 'bg-black/62 text-[#F3F4F6] border-white/20'
      : 'bg-[#15181E]/52 text-[#F3F4F6] border-white/20';

  const cardSurfaceClass = isLight
    ? 'bg-white/85 text-[#1B1B1F] border-black/10'
    : 'bg-[#1E2025]/85 text-[#F3F4F6] border-white/10';

  const pinnedApps = SAMPLE_APPS.filter((a) => a.pinned);
  const dockApps = SAMPLE_APPS.filter((a) => a.dock);
  const filteredDrawer = SAMPLE_APPS.filter((a) =>
    a.label.toLowerCase().includes(drawerQuery.trim().toLowerCase())
  );
  const mathResult = safeEvalMath(searchQuery);
  const searchResults = searchQuery.trim()
    ? SAMPLE_APPS.filter((a) =>
        a.label.toLowerCase().includes(searchQuery.trim().toLowerCase())
      )
    : [];

  const groupedCategories = useMemo(() => {
    const groups: Record<string, PreviewApp[]> = {};
    for (const app of SAMPLE_APPS) {
      if (!groups[app.category]) groups[app.category] = [];
      groups[app.category].push(app);
    }
    return Object.entries(groups) as [PreviewApp['category'], PreviewApp[]][];
  }, []);

  const hours = String(now.getHours()).padStart(2, '0');
  const mins = String(now.getMinutes()).padStart(2, '0');
  const dateLabel = now.toLocaleDateString('ar-EG', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });

  const renderAppIcon = (app: PreviewApp, sizeClass = 'w-12 h-12') => (
    <div
      style={{ background: app.bg, ...iconStyle }}
      className={`${sizeClass} relative flex items-center justify-center shrink-0 transition-transform duration-150 group-hover:scale-105 shadow-md`}
    >
      {app.icon}
    </div>
  );

  // Compute synced home screen upward lift + drawer drag progress
  const dragProgress = drawerOpen ? Math.min(1, Math.max(0, drawerDragY) / 180) : 1;
  const homeLiftY = drawerOpen ? -40 * (1 - dragProgress) : 0;
  const homeLiftScale = drawerOpen ? 0.95 + 0.05 * dragProgress : 1;
  const homeLiftOpacity = drawerOpen ? 0.68 + 0.32 * dragProgress : 1;

  const handleHomePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (pillRef.current && pillRef.current.contains(e.target as Node)) return;
    homeSwipeRef.current = { active: true, startY: e.clientY };
  };

  const handleHomePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!homeSwipeRef.current.active) return;
    const dy = e.clientY - homeSwipeRef.current.startY;
    homeSwipeRef.current.active = false;
    if (dy < -32) {
      setDrawerDragY(0);
      setDrawerOpen(true);
    }
  };

  const handleDrawerPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    const tag = (e.target as HTMLElement).tagName.toLowerCase();
    if (tag === 'input') return;
    drawerSwipeRef.current = { active: true, startY: e.clientY, dragging: false };
  };

  const handleDrawerPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const st = drawerSwipeRef.current;
    if (!st.active) return;
    const dy = e.clientY - st.startY;
    const inScrollArea =
      drawerScrollRef.current && drawerScrollRef.current.contains(e.target as Node);
    const atTop =
      !inScrollArea ||
      !drawerScrollRef.current ||
      drawerScrollRef.current.scrollTop <= 0;
    if (!st.dragging && dy > 8 && atTop) {
      st.dragging = true;
      setIsDraggingDrawer(true);
    }
    if (st.dragging && dy > 0) {
      setDrawerDragY(dy * 0.9);
    }
  };

  const handleDrawerPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    const st = drawerSwipeRef.current;
    if (!st.active) return;
    st.active = false;
    const finalDy = (e.clientY - st.startY) * 0.9;
    if (st.dragging) {
      st.dragging = false;
      setIsDraggingDrawer(false);
      if (finalDy > 32) {
        setDrawerOpen(false);
      }
      setDrawerDragY(0);
    }
  };

  return (
    <div className="flex flex-col items-center">
      {/* Phone Outer Frame */}
      <div className="w-[336px] h-[676px] rounded-[42px] p-[10px] bg-[#16191f] shadow-[0_24px_60px_rgba(15,23,42,0.28)] select-none">
        <div
          ref={screenRef}
          className="relative w-full h-full rounded-[33px] overflow-hidden flex flex-col"
        >
          {/* High-contrast coastal twilight wallpaper (pure CSS/SVG so drawer transparency pops with zero text noise) */}
          <div
            aria-hidden="true"
            className="absolute inset-0"
            style={{
              background:
                'linear-gradient(180deg, #0b1623 0%, #122a40 34%, #1e4b66 54%, #2b6b7c 68%, #d49a6a 76%, #132c3d 80%, #091724 100%)',
            }}
          />
          {/* Subtle atmospheric mountain silhouette */}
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
            <span>{hours}:{mins}</span>
            <div className="w-16 h-4 rounded-full bg-black/50" aria-hidden="true" />
            <span>84%</span>
          </div>

          {/* HOME LAYER (lifts upward in sync when App Drawer opens!) */}
          <div
            onPointerDown={handleHomePointerDown}
            onPointerUp={handleHomePointerUp}
            style={{
              transform: `translate3d(0, ${homeLiftY}px, 0) scale(${homeLiftScale})`,
              opacity: homeLiftOpacity,
              transition: isDraggingDrawer
                ? 'none'
                : drawerOpen
                ? 'transform 90ms cubic-bezier(0.16, 1, 0.3, 1), opacity 90ms ease-out'
                : 'transform 75ms cubic-bezier(0.16, 1, 0.3, 1), opacity 75ms ease-out',
            }}
            className="relative z-10 flex-1 flex flex-col px-4 pt-3 pb-3 will-change-transform"
          >
            {/* Clock & Settings Row */}
            <div className="relative flex items-start justify-center pt-3 pb-4">
              <button
                type="button"
                onClick={() => {
                  if (feedEnabled) setGlanceOpen(true);
                  else showToast('الخلاصة السريعة معطلة من الإعدادات');
                }}
                className="flex flex-col items-center cursor-pointer rounded-2xl px-4 py-1 hover:bg-white/10 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white/60"
                title="اضغط لفتح الخلاصة السريعة وحالة الجهاز"
              >
                <span
                  className="text-[58px] leading-none text-white tabular-nums tracking-tight drop-shadow-[0_4px_14px_rgba(0,0,0,0.45)]"
                  style={{ fontWeight: 800, fontFamily: 'var(--font-display)' }}
                >
                  {hours}:{mins}
                </span>
                <span className="mt-1 text-[12px] font-semibold text-white/95 drop-shadow-[0_1px_6px_rgba(0,0,0,0.45)]">
                  {dateLabel}
                </span>
              </button>
            </div>

            {/* Pinned Apps Grid */}
            <div
              className="flex-1 grid gap-y-4 gap-x-2 content-start pt-4"
              style={{ gridTemplateColumns: `repeat(${homeCols}, minmax(0, 1fr))` }}
            >
              {/* Primary Launcher Settings icon inside Home Screen grid */}
              <button
                type="button"
                onClick={() => setSettingsOpen(true)}
                className="group flex flex-col items-center gap-1.5 cursor-pointer focus-visible:outline-none"
                title="فتح إعدادات اللانشر"
              >
                {renderAppIcon(
                  {
                    id: 'launcher_settings',
                    label: 'الإعدادات',
                    category: 'tools',
                    bg: 'linear-gradient(135deg,#0078D4,#2B88D8)',
                    icon: <Settings className="w-5 h-5 text-white" />,
                  },
                  'w-11 h-11'
                )}
                {showLabels && (
                  <span className="text-[11px] font-medium text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.65)] truncate max-w-full">
                    الإعدادات
                  </span>
                )}
              </button>

              {pinnedApps.map((app) => (
                <button
                  key={app.id}
                  type="button"
                  onClick={() => showToast(`فتح ${app.label}`)}
                  className="group flex flex-col items-center gap-1.5 cursor-pointer focus-visible:outline-none"
                >
                  {renderAppIcon(app, 'w-11 h-11')}
                  {showLabels && (
                    <span className="text-[11px] font-medium text-white drop-shadow-[0_1px_4px_rgba(0,0,0,0.65)] truncate max-w-full">
                      {app.label}
                    </span>
                  )}
                </button>
              ))}
            </div>

            {/* Search Pill (fixed: long-press to drag, tap to search) */}
            {showSearchBar && (
              <div className="relative flex justify-center my-2 z-20">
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
                      isDragArmed ? 1.05 : isHolding ? 0.98 : 1
                    })`,
                    touchAction: 'none',
                  }}
                  className={`w-[82%] h-[44px] rounded-[24px] px-4 flex items-center gap-2.5 backdrop-blur-xl transition-[box-shadow,background-color,border-color] duration-150 cursor-pointer border ${
                    isLight
                      ? 'bg-white/85 text-[#5B606A] border-white/70'
                      : 'bg-[#22252B]/80 text-[#D0D5DC] border-white/15'
                  } ${
                    isDragArmed
                      ? 'ring-2 ring-[#0078D4] shadow-[0_12px_28px_rgba(0,120,212,0.45)]'
                      : 'shadow-[0_6px_18px_rgba(0,0,0,0.22)]'
                  }`}
                >
                  <Search className="w-4 h-4 shrink-0 opacity-80" />
                  <span className="text-[13px] font-medium truncate flex-1 text-right">
                    {isDragArmed ? 'اسحب لتغيير المكان' : 'supr search'}
                  </span>
                </div>
              </div>
            )}

            {/* Floating Dock */}
            <div
              className={`flex items-center justify-between gap-2 px-3 py-2.5 rounded-[24px] backdrop-blur-xl border ${
                isLight
                  ? 'bg-white/75 border-white/60'
                  : 'bg-[#181A1F]/70 border-white/15'
              }`}
            >
              <div className="flex items-center justify-around flex-1 gap-1.5">
                {dockApps.map((app) => (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() => showToast(`فتح ${app.label}`)}
                    className="group cursor-pointer focus-visible:outline-none"
                    title={app.label}
                  >
                    {renderAppIcon(app, 'w-10 h-10')}
                  </button>
                ))}
              </div>
              <button
                type="button"
                onClick={() => setDrawerOpen(true)}
                aria-label="فتح درج التطبيقات"
                className="w-10 h-10 rounded-xl flex items-center justify-center text-[#0078D4] hover:bg-[#0078D4]/15 transition-colors cursor-pointer shrink-0"
              >
                <Grid className="w-5 h-5" />
              </button>
            </div>
          </div>

          {/* TRANSPARENT FROSTED APP DRAWER (fast 90ms open / 75ms close + swipe-down to close) */}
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
              opacity: drawerOpen ? Math.max(0.55, 1 - drawerDragY / 240) : 0,
              pointerEvents: drawerOpen ? 'auto' : 'none',
              transition: isDraggingDrawer
                ? 'none'
                : drawerOpen
                ? 'transform 90ms cubic-bezier(0.16, 1, 0.3, 1), opacity 90ms ease-out'
                : 'transform 75ms cubic-bezier(0.4, 0, 1, 1), opacity 75ms ease-in',
            }}
            className={`absolute inset-x-0 bottom-0 top-5 z-30 rounded-t-[30px] border-t backdrop-blur-2xl flex flex-col will-change-transform ${drawerBgClass}`}
          >
            <button
              type="button"
              onClick={() => setDrawerOpen(false)}
              aria-label="إغلاق درج التطبيقات"
              className="w-full pt-3 pb-2 flex justify-center cursor-pointer"
            >
              <span className="w-10 h-1 rounded-full bg-current opacity-30" />
            </button>

              <div className="px-4 pb-2 flex items-center gap-2">
                <div
                  className={`flex-1 flex items-center gap-2 h-9 px-3 rounded-full border ${
                    isLight
                      ? 'bg-white/70 border-black/10'
                      : 'bg-white/10 border-white/15'
                  }`}
                >
                  <Search className="w-3.5 h-3.5 opacity-70 shrink-0" />
                  <input
                    type="text"
                    value={drawerQuery}
                    onChange={(e) => setDrawerQuery(e.target.value)}
                    placeholder="ابحث عن تطبيق…"
                    className="w-full bg-transparent text-[12px] outline-none placeholder:opacity-65"
                  />
                </div>
                <button
                  type="button"
                  onClick={() => setDrawerOpen(false)}
                  aria-label="إغلاق"
                  className="w-9 h-9 rounded-full flex items-center justify-center hover:bg-black/10 cursor-pointer shrink-0"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              <div
                className={`mx-4 mb-3 p-1 rounded-full flex border ${
                  isLight
                    ? 'bg-white/55 border-black/10'
                    : 'bg-white/10 border-white/15'
                }`}
              >
                <button
                  type="button"
                  onClick={() => setDrawerTab('all')}
                  className={`flex-1 h-7 rounded-full text-[12px] font-semibold transition-colors cursor-pointer whitespace-nowrap ${
                    drawerTab === 'all'
                      ? 'bg-[#0078D4] text-white'
                      : 'opacity-75 hover:opacity-100'
                  }`}
                >
                  كل التطبيقات
                </button>
                <button
                  type="button"
                  onClick={() => setDrawerTab('categories')}
                  className={`flex-1 h-7 rounded-full text-[12px] font-semibold transition-colors cursor-pointer whitespace-nowrap ${
                    drawerTab === 'categories'
                      ? 'bg-[#0078D4] text-white'
                      : 'opacity-75 hover:opacity-100'
                  }`}
                >
                  الفئات
                </button>
              </div>

              <div
                ref={drawerScrollRef}
                className="flex-1 overflow-y-auto px-4 pb-5"
              >
                {drawerTab === 'all' ? (
                  filteredDrawer.length === 0 ? (
                    <p className="text-center text-[12px] opacity-70 py-10">
                      مفيش تطبيقات مطابقة
                    </p>
                  ) : drawerStyle === 'grid' ? (
                    <div className="grid grid-cols-4 gap-x-2 gap-y-4">
                      {filteredDrawer.map((app) => (
                        <button
                          key={app.id}
                          type="button"
                          onClick={() => {
                            showToast(`فتح ${app.label}`);
                            setDrawerOpen(false);
                          }}
                          className="group flex flex-col items-center gap-1.5 cursor-pointer"
                        >
                          {renderAppIcon(app, 'w-11 h-11')}
                          <span className="text-[11px] font-medium truncate max-w-full">
                            {app.label}
                          </span>
                        </button>
                      ))}
                    </div>
                  ) : (
                    <div className="flex flex-col divide-y divide-current/10">
                      {filteredDrawer.map((app) => (
                        <button
                          key={app.id}
                          type="button"
                          onClick={() => {
                            showToast(`فتح ${app.label}`);
                            setDrawerOpen(false);
                          }}
                          className="flex items-center gap-3 py-2 cursor-pointer text-right hover:bg-white/10 rounded-lg px-2"
                        >
                          {renderAppIcon(app, 'w-9 h-9')}
                          <span className="text-[13px] font-medium">{app.label}</span>
                        </button>
                      ))}
                    </div>
                  )
                ) : (
                  <div className="grid grid-cols-2 gap-3">
                    {groupedCategories.map(([cat, apps]) => (
                      <div
                        key={cat}
                        className={`rounded-[22px] p-3 border backdrop-blur-md ${
                          isLight
                            ? 'bg-white/55 border-white/60'
                            : 'bg-white/12 border-white/20'
                        }`}
                      >
                        <div className="flex items-center justify-between mb-2">
                          <span className="text-[12px] font-bold truncate">
                            {CATEGORY_LABELS[cat]}
                          </span>
                          <span className="text-[11px] font-mono tabular-nums opacity-75">
                            {apps.length}
                          </span>
                        </div>
                        <div className="grid grid-cols-2 gap-2 place-items-center">
                          {apps.slice(0, 4).map((app) => (
                            <button
                              key={app.id}
                              type="button"
                              onClick={() => {
                                showToast(`فتح ${app.label}`);
                                setDrawerOpen(false);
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
                )}
              </div>
          </div>

          {/* SUPR SEARCH DIALOG */}
          {searchOpen && (
            <div
              className="absolute inset-0 z-40 bg-black/45 backdrop-blur-sm flex items-start justify-center p-4 pt-20"
              onClick={() => setSearchOpen(false)}
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className={`w-full rounded-[24px] p-4 border backdrop-blur-xl shadow-2xl ${cardSurfaceClass}`}
              >
                <div className="flex items-center gap-2 border border-current/15 rounded-full px-3 h-10 mb-3">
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
                  <div className="px-3 py-2 mb-2 rounded-xl bg-[#0078D4]/15 text-[#0078D4] font-mono text-[16px] font-semibold tabular-nums">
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
                          showToast(`فتح ${app.label}`);
                          setSearchOpen(false);
                        }}
                        className="flex items-center gap-3 p-2 rounded-xl hover:bg-current/5 cursor-pointer text-right"
                      >
                        {renderAppIcon(app, 'w-8 h-8')}
                        <span className="text-[13px] font-medium">{app.label}</span>
                      </button>
                    ))
                  )}
                </div>
              </div>
            </div>
          )}

          {/* GLANCE FEED DIALOG (Newly Wired to Clock Tap!) */}
          {glanceOpen && (
            <div
              className="absolute inset-0 z-40 bg-black/45 backdrop-blur-sm flex items-center justify-center p-4"
              onClick={() => setGlanceOpen(false)}
            >
              <div
                onClick={(e) => e.stopPropagation()}
                className={`w-full rounded-[24px] p-4 border backdrop-blur-xl shadow-2xl ${cardSurfaceClass}`}
              >
                <div className="flex items-center justify-between mb-3">
                  <h3 className="text-[15px] font-bold">حالة الجهاز والخلاصة</h3>
                  <button
                    type="button"
                    onClick={() => setGlanceOpen(false)}
                    className="cursor-pointer opacity-70 hover:opacity-100"
                  >
                    <X className="w-4 h-4" />
                  </button>
                </div>
                <div className="grid grid-cols-3 gap-2 mb-4 text-center">
                  <div className="py-2 rounded-xl bg-current/5">
                    <div className="text-[11px] opacity-65">الرام</div>
                    <div className="text-[12px] font-mono font-semibold tabular-nums">3.8/8G</div>
                  </div>
                  <div className="py-2 rounded-xl bg-current/5">
                    <div className="text-[11px] opacity-65">البطارية</div>
                    <div className="text-[12px] font-mono font-semibold tabular-nums">84%</div>
                  </div>
                  <div className="py-2 rounded-xl bg-current/5">
                    <div className="text-[11px] opacity-65">التخزين</div>
                    <div className="text-[12px] font-mono font-semibold tabular-nums">64/128G</div>
                  </div>
                </div>

                <div className="text-[13px] font-bold mb-2">ملاحظات سريعة</div>
                <div className="flex gap-1.5 mb-2.5">
                  <input
                    type="text"
                    value={newNote}
                    onChange={(e) => setNewNote(e.target.value)}
                    placeholder="اكتب ملاحظة سريعة…"
                    className="flex-1 bg-current/5 border border-current/15 rounded-lg px-2.5 py-1.5 text-[12px] outline-none"
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && newNote.trim()) {
                        setNotes((prev) => [newNote.trim(), ...prev]);
                        setNewNote('');
                      }
                    }}
                  />
                  <button
                    type="button"
                    onClick={() => {
                      if (!newNote.trim()) return;
                      setNotes((prev) => [newNote.trim(), ...prev]);
                      setNewNote('');
                    }}
                    className="px-3 py-1.5 rounded-lg bg-[#0078D4] text-white text-[12px] font-medium cursor-pointer whitespace-nowrap"
                  >
                    إضافة
                  </button>
                </div>

                <div className="max-h-36 overflow-y-auto divide-y divide-current/10">
                  {notes.length === 0 ? (
                    <p className="text-[11px] opacity-60 py-2 text-center">لا توجد ملاحظات حالياً</p>
                  ) : (
                    notes.map((n, idx) => (
                      <div key={`${n}-${idx}`} className="flex items-center justify-between py-2 gap-2 text-[12px]">
                        <span className="truncate">{n}</span>
                        <button
                          type="button"
                          onClick={() => setNotes((prev) => prev.filter((_, i) => i !== idx))}
                          aria-label="حذف الملاحظة"
                          className="opacity-60 hover:opacity-100 hover:text-red-500 cursor-pointer shrink-0"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </div>
              </div>
            </div>
          )}

          {/* IN-PHONE SETTINGS SCREEN */}
          {settingsOpen && (
            <div
              className={`absolute inset-0 z-40 flex flex-col ${
                theme === 'light'
                  ? 'bg-[#F3F5F8] text-[#1B1B1F]'
                  : theme === 'amoled'
                  ? 'bg-black text-[#F3F4F6]'
                  : 'bg-[#111317] text-[#F3F4F6]'
              }`}
            >
              <div className="flex items-center gap-2 px-4 pt-8 pb-3 border-b border-current/10">
                <button
                  type="button"
                  onClick={() => setSettingsOpen(false)}
                  aria-label="رجوع"
                  className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-current/10 cursor-pointer"
                >
                  <ChevronRight className="w-5 h-5" />
                </button>
                <span className="text-[15px] font-bold">إعدادات اللانشر</span>
              </div>

              <div className="flex-1 overflow-y-auto px-4 py-3 space-y-4 text-[12px]">
                <div>
                  <div className="text-[11px] font-bold text-[#0078D4] mb-1.5">الثيم</div>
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
                        className={`py-2 rounded-lg font-medium border cursor-pointer transition-colors ${
                          theme === val
                            ? 'bg-[#0078D4] text-white border-[#0078D4]'
                            : 'border-current/15 hover:bg-current/5'
                        }`}
                      >
                        {lbl}
                      </button>
                    ))}
                  </div>
                </div>

                <div>
                  <div className="text-[11px] font-bold text-[#0078D4] mb-1.5">شكل الأيقونات</div>
                  <select
                    value={shape}
                    onChange={(e) => setShape(e.target.value as IconShape)}
                    className="w-full py-2 px-2.5 rounded-lg border border-current/15 bg-transparent outline-none"
                  >
                    {SHAPE_LABELS.map((sh) => (
                      <option key={sh.id} value={sh.id} className="text-black">
                        {sh.label}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <div className="flex justify-between mb-1">
                    <span className="font-medium">استدارة الحواف</span>
                    <span className="font-mono text-[#0078D4] tabular-nums">{cornerRadius}%</span>
                  </div>
                  <input
                    type="range"
                    min={0}
                    max={50}
                    value={cornerRadius}
                    onChange={(e) => setCornerRadius(Number(e.target.value))}
                    className="w-full accent-[#0078D4]"
                  />
                </div>

                <div className="space-y-2 pt-1 border-t border-current/10">
                  <div className="flex items-center justify-between">
                    <span>عرض الدرج</span>
                    <button
                      type="button"
                      onClick={() => setDrawerStyle((s) => (s === 'grid' ? 'list' : 'grid'))}
                      className="px-2.5 py-1 rounded-md border border-current/15 cursor-pointer"
                    >
                      {drawerStyle === 'grid' ? 'شبكة' : 'قائمة'}
                    </button>
                  </div>
                  <div className="flex items-center justify-between">
                    <span>أعمدة الرئيسية</span>
                    <div className="flex gap-1">
                      {[3, 4, 5].map((c) => (
                        <button
                          key={c}
                          type="button"
                          onClick={() => setHomeCols(c)}
                          className={`w-7 h-7 rounded-md font-mono cursor-pointer ${
                            homeCols === c ? 'bg-[#0078D4] text-white' : 'border border-current/15'
                          }`}
                        >
                          {c}
                        </button>
                      ))}
                    </div>
                  </div>
                  <label className="flex items-center justify-between cursor-pointer">
                    <span>إظهار الأسماء</span>
                    <input
                      type="checkbox"
                      checked={showLabels}
                      onChange={(e) => setShowLabels(e.target.checked)}
                      className="accent-[#0078D4]"
                    />
                  </label>
                  <label className="flex items-center justify-between cursor-pointer">
                    <span>إظهار شريط البحث</span>
                    <input
                      type="checkbox"
                      checked={showSearchBar}
                      onChange={(e) => setShowSearchBar(e.target.checked)}
                      className="accent-[#0078D4]"
                    />
                  </label>
                  <label className="flex items-center justify-between cursor-pointer">
                    <span>الخلاصة السريعة عند الضغط على الساعة</span>
                    <input
                      type="checkbox"
                      checked={feedEnabled}
                      onChange={(e) => setFeedEnabled(e.target.checked)}
                      className="accent-[#0078D4]"
                    />
                  </label>
                </div>

                <button
                  type="button"
                  onClick={() => {
                    resetPillPosition();
                    setSettingsOpen(false);
                  }}
                  className="w-full py-2 rounded-lg border border-current/20 font-medium hover:bg-current/5 cursor-pointer"
                >
                  إعادة تعيين مكان شريط البحث
                </button>
              </div>
            </div>
          )}

          {/* Toast feedback */}
          {toast && (
            <div className="pointer-events-none absolute bottom-20 left-1/2 -translate-x-1/2 z-50 px-3.5 py-1.5 rounded-full bg-black/80 text-white text-[11px] font-medium whitespace-nowrap shadow-lg">
              {toast}
            </div>
          )}
        </div>
      </div>

      {/* Quick Action Bar directly beneath phone */}
      <div className="mt-4 flex flex-wrap items-center justify-center gap-2">
        <button
          type="button"
          onClick={() => {
            setSettingsOpen(false);
            setGlanceOpen(false);
            setSearchOpen(false);
            setDrawerOpen((o) => !o);
          }}
          className="px-3.5 py-2 text-[12px] font-medium rounded-lg border border-[#d6dde6] bg-white text-[#141920] hover:bg-[#f0f4f8] transition-colors cursor-pointer whitespace-nowrap"
        >
          {drawerOpen ? 'إغلاق درج التطبيقات' : 'تجربة الدرج الشفاف'}
        </button>
        <button
          type="button"
          onClick={resetPillPosition}
          className="px-3.5 py-2 text-[12px] font-medium rounded-lg border border-[#d6dde6] bg-white text-[#141920] hover:bg-[#f0f4f8] transition-colors cursor-pointer whitespace-nowrap"
        >
          إرجاع شريط البحث
        </button>
      </div>
    </div>
  );
};
