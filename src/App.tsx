import React, { useState } from 'react';
import { Download } from 'lucide-react';
import { LauncherPhonePreview } from './components/LauncherPhonePreview';
import { FixesView } from './components/FixesView';
import { ProjectExplorerView } from './components/ProjectExplorerView';

type ActiveTab = 'preview' | 'fixes' | 'files';

export default function App() {
  const [activeTab, setActiveTab] = useState<ActiveTab>('preview');
  const [legacyBugMode, setLegacyBugMode] = useState<boolean>(false);

  return (
    <div className="min-h-screen flex flex-col bg-[#f4f6f9] text-[#141920]">
      {/* 3-Zone Top Bar */}
      <header className="sticky top-0 z-40 bg-white/95 backdrop-blur-md border-b border-[#dde3ea]">
        <div className="max-w-[1200px] mx-auto px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Brand Wordmark */}
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('preview');
            }}
            className="text-[18px] font-bold tracking-tight text-[#141920] whitespace-nowrap shrink-0"
            style={{ fontFamily: 'var(--font-display)' }}
          >
            Suprnova Launcher
          </a>

          {/* Zone 2: Clean Single-Line Text Navigation */}
          <nav className="hidden md:flex items-center gap-7 text-[14px] font-medium text-[#4b5563]">
            <button
              type="button"
              onClick={() => setActiveTab('preview')}
              className={`py-1 cursor-pointer whitespace-nowrap shrink-0 border-b-2 transition-colors ${
                activeTab === 'preview'
                  ? 'border-[#0078D4] text-[#141920]'
                  : 'border-transparent hover:text-[#141920]'
              }`}
            >
              المعاينة التفاعلية
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('fixes')}
              className={`py-1 cursor-pointer whitespace-nowrap shrink-0 border-b-2 transition-colors ${
                activeTab === 'fixes'
                  ? 'border-[#0078D4] text-[#141920]'
                  : 'border-transparent hover:text-[#141920]'
              }`}
            >
              الإصلاحات والتعديلات
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('files')}
              className={`py-1 cursor-pointer whitespace-nowrap shrink-0 border-b-2 transition-colors ${
                activeTab === 'files'
                  ? 'border-[#0078D4] text-[#141920]'
                  : 'border-transparent hover:text-[#141920]'
              }`}
            >
              ملفات المشروع
            </button>
          </nav>

          {/* Zone 3: Primary Download Action */}
          <a
            href="/SuprnovaLauncher.zip"
            download="SuprnovaLauncher.zip"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-[#0078D4] text-white text-[13px] font-semibold hover:bg-[#0064b3] transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="w-4 h-4 shrink-0" />
            <span>تحميل المشروع (ZIP)</span>
          </a>
        </div>
      </header>

      {/* Mobile Tab Switcher */}
      <div className="md:hidden border-b border-[#dde3ea] bg-white px-4 py-2 flex items-center gap-1">
        {(
          [
            ['preview', 'المعاينة'],
            ['fixes', 'الإصلاحات'],
            ['files', 'الملفات'],
          ] as [ActiveTab, string][]
        ).map(([id, label]) => (
          <button
            key={id}
            type="button"
            onClick={() => setActiveTab(id)}
            className={`flex-1 py-2 text-[13px] font-medium rounded-lg cursor-pointer whitespace-nowrap ${
              activeTab === id
                ? 'bg-[#0078D4]/10 text-[#0078D4]'
                : 'text-[#4b5563]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {/* Main Content */}
      <main id="top" className="flex-1">
        {activeTab === 'preview' && (
          <section className="max-w-[1200px] mx-auto px-6 py-10 lg:py-14">
            <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_380px] gap-12 items-start">
              {/* Right Column (Leading in RTL): Summary & Controls */}
              <div className="space-y-8 pt-2">
                <div>
                  <p className="text-[13px] text-[#526071] mb-2">
                    com.fluentlite.launcher · الإصدار 2.5 · أندرويد 7–16 · 51 ملف منظم
                  </p>
                  <h1 className="text-[clamp(2rem,3.6vw,3rem)] font-bold leading-[1.18] tracking-tight text-[#141920] max-w-2xl [text-wrap:balance]">
                    مشروع Suprnova Launcher منظّم ومعدّل وجاهز للبناء
                  </h1>
                  <p className="mt-4 text-[16px] text-[#4b5563] leading-relaxed max-w-2xl">
                    تم ترتيب كل ملفات Java وXML وصور الأيقونات داخل هيكل Android Studio القياسي مع إضافة ملفات Gradle الناقصة وتنفيذ كل التعديلات المطلوبة.
                  </p>
                </div>

                {/* Live Before/After Drag Mode Switcher */}
                <div className="border-y border-[#dde3ea] py-6">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div>
                      <h2 className="text-[16px] font-bold text-[#141920]">
                        جرّب إصلاح كبسولة البحث مباشرة
                      </h2>
                      <p className="text-[14px] text-[#526071] mt-1">
                        {legacyBugMode
                          ? 'الوضع القديم: بمجرد لمس وسحب الكبسولة تتحرك فوراً بالخطأ.'
                          : 'الوضع المعدّل: المس أو اسحب الكبسولة بسرعة ولن تتحرك — اضغط مطولاً فقط لتفعيل التحريك.'}
                      </p>
                    </div>
                    <div className="flex items-center p-1 bg-[#e9edf2] rounded-lg shrink-0">
                      <button
                        type="button"
                        onClick={() => setLegacyBugMode(false)}
                        className={`px-3 py-1.5 text-[12px] font-semibold rounded-md cursor-pointer transition-colors whitespace-nowrap ${
                          !legacyBugMode
                            ? 'bg-white text-[#141920] shadow-sm'
                            : 'text-[#526071] hover:text-[#141920]'
                        }`}
                      >
                        بعد الإصلاح
                      </button>
                      <button
                        type="button"
                        onClick={() => setLegacyBugMode(true)}
                        className={`px-3 py-1.5 text-[12px] font-semibold rounded-md cursor-pointer transition-colors whitespace-nowrap ${
                          legacyBugMode
                            ? 'bg-white text-[#b42318] shadow-sm'
                            : 'text-[#526071] hover:text-[#141920]'
                        }`}
                      >
                        قبل الإصلاح
                      </button>
                    </div>
                  </div>
                </div>

                {/* Clean Key Modifications List */}
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-x-8 gap-y-5">
                  <div>
                    <h3 className="text-[15px] font-bold text-[#141920] mb-1">
                      1. سحب بالضغط المطول فقط
                    </h3>
                    <p className="text-[14px] text-[#4b5563] leading-relaxed">
                      كبسولة البحث لا تتحرك باللمس العادي؛ التحريك يعمل بعد الضغط المطول مع تقييد المكان داخل الشاشة.
                    </p>
                  </div>
                  <div>
                    <h3 className="text-[15px] font-bold text-[#141920] mb-1">
                      2. درج شفاف وسريع بالسحب
                    </h3>
                    <p className="text-[14px] text-[#4b5563] leading-relaxed">
                      اسحب للأعلى لفتح الدرج خلال 90ms (مع رفع أيقونات الرئيسية للأعلى)، واسحب للأسفل لإغلاقه فوراً خلال 75ms.
                    </p>
                  </div>
                  <div>
                    <h3 className="text-[15px] font-bold text-[#141920] mb-1">
                      3. الأيقونات الأصلية كما هي
                    </h3>
                    <p className="text-[14px] text-[#4b5563] leading-relaxed">
                      رجعنا شكل الأيقونات للوضع الأصلي (squircle) بدون تغيير قلب الأيقونة — التغيير للقالب الخارجي فقط.
                    </p>
                  </div>
                  <div>
                    <h3 className="text-[15px] font-bold text-[#141920] mb-1">
                      4. ساعة بأرقام أكثر سُمكاً
                    </h3>
                    <p className="text-[14px] text-[#4b5563] leading-relaxed">
                      خط عريض وزن 800 وحجم 60sp مع ربط الضغط على الساعة بنافذة حالة الجهاز والملاحظات.
                    </p>
                  </div>
                </div>

                {/* Secondary Navigation Actions */}
                <div className="flex flex-wrap items-center gap-3 pt-2">
                  <button
                    type="button"
                    onClick={() => setActiveTab('fixes')}
                    className="px-5 py-2.5 rounded-lg bg-[#141920] text-white text-[14px] font-semibold hover:bg-[#242c38] transition-colors cursor-pointer whitespace-nowrap"
                  >
                    مراجعة تفاصيل الإصلاحات
                  </button>
                  <button
                    type="button"
                    onClick={() => setActiveTab('files')}
                    className="px-5 py-2.5 rounded-lg border border-[#cfd7e2] bg-white text-[#141920] text-[14px] font-semibold hover:bg-[#f0f4f8] transition-colors cursor-pointer whitespace-nowrap"
                  >
                    تصفح ملفات المشروع
                  </button>
                </div>
              </div>

              {/* Left Column: Live Interactive Phone Preview */}
              <div className="flex justify-center lg:justify-end">
                <LauncherPhonePreview legacyBugMode={legacyBugMode} />
              </div>
            </div>
          </section>
        )}

        {activeTab === 'fixes' && <FixesView />}
        {activeTab === 'files' && <ProjectExplorerView />}
      </main>

      <footer className="border-t border-[#dde3ea] bg-white py-5 px-6 mt-8">
        <div className="max-w-[1200px] mx-auto flex flex-wrap items-center justify-between gap-3 text-[13px] text-[#526071]">
          <span>© 2026 Bassem@Gabber — Suprnova Launcher v2.5</span>
          <span>افتح المجلد داخل Android Studio ثم اختر Build APK(s)</span>
        </div>
      </footer>
    </div>
  );
}
