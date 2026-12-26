import React from 'react';

interface FixItem {
  id: string;
  file: string;
  title: string;
  summary: string;
  before?: string;
  after: string;
}

const FIXES: FixItem[] = [
  {
    id: 'search-pill',
    file: 'MainActivity.java',
    title: 'إصلاح كبسولة البحث (تتحرك بالضغط المطول فقط)',
    summary:
      'تم إلغاء التحريك الفوري عند لمس الشريط. الآن يجب الضغط مطولاً (450ms تقريباً) لتفعيل التحريك مع اهتزاز خفيف، وتقييد الحركة داخل حدود الشاشة، بينما الضغطة السريعة تفتح البحث مباشرة مع إظهار الكيبورد.',
    before: `case MotionEvent.ACTION_MOVE:
    if (!moved && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
        moved = true;
    }
    if (moved) {
        v.setTranslationX(startTx + dx);
        v.setTranslationY(startTy + dy);
    }`,
    after: `case MotionEvent.ACTION_DOWN:
    ui.postDelayed(armDragRunnable, longPressTimeout);
    return true;
case MotionEvent.ACTION_MOVE:
    if (!dragArmed) {
        if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
            ui.removeCallbacks(armDragRunnable);
            cancelledByMove = true;
        }
        return true;
    }
    float[] clamped = clampSearchTranslation(v, startTx + dx, startTy + dy);
    v.setTranslationX(clamped[0]);
    v.setTranslationY(clamped[1]);`,
  },
  {
    id: 'settings-home-icon',
    file: 'activity_main.xml · MainActivity.java · ic_settings_tile.xml',
    title: 'إزالة كبسولة الإعدادات العلوية ووضعها كأيقونة رئيسية',
    summary:
      'تم حذف زر الإعدادات (btnSettings) من الركن العلوي بجانب الساعة، وإضافة «الإعدادات» كأيقونة تطبيق رئيسية داخل شبكة الشاشة الرئيسية تتبع نفس القالب المختار وتفتح شاشة إعدادات اللانشر مباشرة.',
    after: `// Always placed in Home Screen grid with selected icon template
homeApps.add(settingsTileItem);
if (isSettingsItem(a)) {
    startActivity(new Intent(this, SettingsActivity.class));
}`,
  },
  {
    id: 'transparent-drawer',
    file: 'values/colors.xml · values-night/colors.xml · bg_sheet_top.xml',
    title: 'درج تطبيقات شفاف (Frosted Glass)',
    summary:
      'تم تقليل عتامة خلفية الدرج في جميع الأوضاع (الفاتح، الداكن، وAMOLED) مع إضافة حد زجاجي رفيع وحواف علوية دائرية 30dp لإظهار الخلفية بوضوح خلف التطبيقات.',
    before: `<color name="surface_sheet">#F2F6F9FC</color>  <!-- فاتح -->
<color name="surface_sheet">#EC15181E</color>  <!-- داكن -->`,
    after: `<color name="surface_sheet">#80F6F9FC</color>  <!-- فاتح شفاف -->
<color name="surface_sheet">#7A15181E</color>  <!-- داكن شفاف -->
amoledSheet.setColor(0x99000000);              // AMOLED شفاف`,
  },
  {
    id: 'drawer-speed-swipe',
    file: 'MainActivity.java',
    title: 'تسريع درج التطبيقات + إغلاق بالسحب للأسفل + رفع أيقونات الرئيسية',
    summary:
      'تم تسريع فتح الدرج إلى 90ms وإغلاقه إلى 75ms مع منحنيات حركة أسرع، وإضافة متابعة مباشرة للإصبع عند السحب للأسفل لإغلاق الدرج بمسافة قصيرة (36dp)، مع أنيميشن يرفع أيقونات الشاشة الرئيسية للأعلى بالتزامن مع فتح الدرج ويعيدها عند الإغلاق.',
    after: `DecelerateInterpolator interp = new DecelerateInterpolator(2.2f);
drawerSheet.animate().translationY(0f).alpha(1f).setDuration(90).setInterpolator(interp).start();
homeLayer.animate().translationY(-dp(44)).scaleX(0.95f).scaleY(0.95f).alpha(0.68f)
    .setDuration(90).setInterpolator(interp).start();`,
  },
  {
    id: 'original-icons',
    file: 'AppCache.java · AppModel.java · Prefs.java',
    title: 'الحفاظ على أيقونات التطبيقات الأصلية (تغيير القالب الخارجي فقط)',
    summary:
      'تم إرجاع القالب الافتراضي إلى squircle الأصلي وإزالة أي طبقات ضوئية أو قناع superellipse مرسوم فوق الأيقونة نفسها، بحيث يحتفظ كل تطبيق بأيقونته الأصلية كاملة دون تعديل وداخل القالب المختار فقط.',
    after: `public static List<String> allShapes() {
    return Arrays.asList("system", "squircle", "circle", "rounded", "teardrop", "hexagon");
}
public static String getIconShape(Context c) {
    return sp(c).getString("icon_shape", "squircle");
}`,
  },
  {
    id: 'bold-clock',
    file: 'activity_main.xml · MainActivity.java',
    title: 'أرقام ساعة أكثر سُمكاً ووضوحاً',
    summary:
      'ترقية الساعة إلى خط sans-serif-black عريض (وزن 800 فعلي على Android 9+) وحجم 60sp مع ظل ناعم لزيادة التباين فوق الخلفيات المختلفة.',
    before: `android:textSize="54sp"
android:fontFamily="sans-serif-medium"`,
    after: `android:textSize="60sp"
android:textStyle="bold"
android:fontFamily="sans-serif-black"
clockText.setTypeface(Typeface.create(Typeface.SANS_SERIF, 800, false));`,
  },
  {
    id: 'glance-notes-fix',
    file: 'MainActivity.java · activity_main.xml',
    title: 'ربط الخلاصة السريعة وإصلاح خطأ حذف الملاحظات',
    summary:
      'ربط الضغط على الساعة/التاريخ بفتح نافذة حالة الجهاز والملاحظات عند تفعيل الخيار، وإصلاح الخطأ الذي كان يحدث عند حذف أكثر من ملاحظة بسبب الاعتماد على فهرس قديم (idx).',
    after: `List<String> fresh = Prefs.getList(this, "sticky_notes");
if (idx >= 0 && idx < fresh.size()) {
    fresh.remove(idx);
    Prefs.saveList(this, "sticky_notes", fresh);
    renderHolder[0].run();
}`,
  },
  {
    id: 'theme-and-guards',
    file: 'Prefs.java · SettingsActivity.java · MainActivity.java',
    title: 'تفعيل تبديل الثيم وحماية الاستقرار وإعادة التنظيم',
    summary:
      'تطبيق الثيم الفاتح/الداكن/AMOLED فعلياً عبر UiModeManager مع إعادة إنشاء الشاشة عند التبديل، إضافة خيار إعادة تعيين مكان شريط البحث، حماية isDrawerScrolledToTop من NullPointerException، إغلاق ExecutorService في onDestroy، وإضافة جميع ملفات Gradle وفرز صور PNG حسب مقاساتها الفعلية.',
    after: `// Gradle + Android Studio ready:
// settings.gradle · build.gradle · gradle.properties · app/build.gradle
// mipmap-mdpi (48px) → mipmap-xxxhdpi (192px) · drawable-nodpi (432px)`,
  },
];

export const FixesView: React.FC = () => {
  return (
    <section className="max-w-[1120px] mx-auto px-6 py-10">
      <div className="mb-8 max-w-2xl">
        <h2 className="text-[28px] font-bold text-[#141920] tracking-tight mb-2">
          ملخص الإصلاحات والتعديلات المنفذة
        </h2>
        <p className="text-[15px] text-[#4b5563] leading-relaxed">
          تم تنفيذ كل تعديل مباشرة داخل ملفات مشروع الأندرويد الجاهز لبرنامج Android Studio، والتحقق من خلوّه من الأخطاء البرمجية والتنسيقية.
        </p>
      </div>

      <div className="divide-y divide-[#dde3ea] border-y border-[#dde3ea] bg-white rounded-2xl">
        {FIXES.map((fix, index) => (
          <article key={fix.id} className="p-6 md:p-7">
            <div className="flex flex-wrap items-baseline justify-between gap-2 mb-2">
              <h3 className="text-[17px] font-bold text-[#141920]">
                {String(index + 1).padStart(2, '0')}. {fix.title}
              </h3>
              <span className="text-[12px] font-mono text-[#526071] dir-ltr">
                {fix.file}
              </span>
            </div>
            <p className="text-[14px] text-[#4b5563] leading-relaxed mb-4 max-w-3xl">
              {fix.summary}
            </p>
            <div
              className={`grid gap-3 ${fix.before ? 'md:grid-cols-2' : 'grid-cols-1'}`}
              dir="ltr"
            >
              {fix.before && (
                <div className="rounded-xl bg-[#f8f9fb] border border-[#e3e8ee] p-3.5 overflow-x-auto">
                  <div className="text-[11px] font-semibold text-[#b42318] mb-2">
                    Before
                  </div>
                  <pre className="text-[12px] leading-relaxed text-[#374151] font-mono">
                    <code>{fix.before}</code>
                  </pre>
                </div>
              )}
              <div className="rounded-xl bg-[#f4f8fc] border border-[#d0e2f5] p-3.5 overflow-x-auto">
                <div className="text-[11px] font-semibold text-[#0078D4] mb-2">
                  After
                </div>
                <pre className="text-[12px] leading-relaxed text-[#16202a] font-mono">
                  <code>{fix.after}</code>
                </pre>
              </div>
            </div>
          </article>
        ))}
      </div>
    </section>
  );
};
