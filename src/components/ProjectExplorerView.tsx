import React, { useMemo, useState } from 'react';
import { Check, Copy, FileCode, Image as ImageIcon, Search } from 'lucide-react';
import projectFilesRaw from '../data/androidProjectFiles.json';

interface ProjectFile {
  path: string;
  name: string;
  size: number;
  isBinary: boolean;
  content?: string;
}

const PROJECT_FILES = projectFilesRaw as ProjectFile[];

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  return `${(bytes / 1024).toFixed(1)} KB`;
}

export const ProjectExplorerView: React.FC = () => {
  const [query, setQuery] = useState('');
  const [selectedPath, setSelectedPath] = useState<string>(
    'app/src/main/java/com/fluentlite/launcher/MainActivity.java'
  );
  const [copied, setCopied] = useState(false);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return PROJECT_FILES;
    return PROJECT_FILES.filter(
      (f) => f.path.toLowerCase().includes(q) || f.name.toLowerCase().includes(q)
    );
  }, [query]);

  const activeFile = useMemo(
    () =>
      PROJECT_FILES.find((f) => f.path === selectedPath) ?? PROJECT_FILES[0],
    [selectedPath]
  );

  const handleCopy = async () => {
    if (!activeFile?.content) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1600);
    } catch {
      // ignore clipboard errors
    }
  };

  return (
    <section className="max-w-[1200px] mx-auto px-6 py-10">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h2 className="text-[28px] font-bold text-[#141920] tracking-tight mb-1">
            ملفات مشروع Android Studio
          </h2>
          <p className="text-[14px] text-[#4b5563] tabular-nums">
            {PROJECT_FILES.length} ملف منظم داخل المسارات القياسية مع ملفات Gradle والنسخ المعدلة.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-[340px_minmax(0,1fr)] rounded-2xl border border-[#d6dde6] bg-white overflow-hidden min-h-[580px]">
        {/* File List Sidebar */}
        <aside className="border-b lg:border-b-0 lg:border-l border-[#d6dde6] flex flex-col bg-[#f8fafc] max-h-[620px]">
          <div className="p-3 border-b border-[#d6dde6]">
            <div className="flex items-center gap-2 bg-white border border-[#d6dde6] rounded-lg px-3 h-9">
              <Search className="w-4 h-4 text-[#64748b] shrink-0" />
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="تصفية الملفات…"
                className="w-full bg-transparent text-[13px] outline-none text-[#141920]"
              />
            </div>
          </div>

          <div className="flex-1 overflow-y-auto p-2 space-y-0.5" dir="ltr">
            {filtered.length === 0 ? (
              <p className="text-center text-[12px] text-[#64748b] py-8">
                No matching files
              </p>
            ) : (
              filtered.map((file) => {
                const active = file.path === activeFile?.path;
                return (
                  <button
                    key={file.path}
                    type="button"
                    onClick={() => setSelectedPath(file.path)}
                    className={`w-full flex items-center gap-2 px-2.5 py-2 rounded-lg text-left transition-colors cursor-pointer ${
                      active
                        ? 'bg-[#0078D4] text-white'
                        : 'text-[#273240] hover:bg-[#e9eff6]'
                    }`}
                  >
                    {file.isBinary ? (
                      <ImageIcon className="w-3.5 h-3.5 shrink-0 opacity-80" />
                    ) : (
                      <FileCode className="w-3.5 h-3.5 shrink-0 opacity-80" />
                    )}
                    <div className="min-w-0 flex-1">
                      <div className="text-[12px] font-medium truncate">
                        {file.name}
                      </div>
                      <div
                        className={`text-[10px] truncate ${
                          active ? 'text-white/80' : 'text-[#64748b]'
                        }`}
                      >
                        {file.path}
                      </div>
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </aside>

        {/* Code Content Pane */}
        <div className="flex flex-col min-w-0 max-h-[620px]">
          <div
            className="px-4 py-3 border-b border-[#d6dde6] flex items-center justify-between gap-3 bg-white"
            dir="ltr"
          >
            <div className="min-w-0">
              <div className="text-[13px] font-mono font-medium text-[#141920] truncate">
                {activeFile?.path}
              </div>
              <div className="text-[11px] text-[#64748b] tabular-nums">
                {activeFile ? formatBytes(activeFile.size) : ''}
              </div>
            </div>

            {!activeFile?.isBinary && activeFile?.content && (
              <button
                type="button"
                onClick={handleCopy}
                className="flex items-center gap-1.5 px-3 py-1.5 text-[12px] font-medium rounded-lg border border-[#d6dde6] bg-white hover:bg-[#f1f5f9] text-[#141920] cursor-pointer whitespace-nowrap shrink-0"
              >
                {copied ? (
                  <>
                    <Check className="w-3.5 h-3.5 text-[#16a34a]" />
                    <span>Copied</span>
                  </>
                ) : (
                  <>
                    <Copy className="w-3.5 h-3.5" />
                    <span>Copy</span>
                  </>
                )}
              </button>
            )}
          </div>

          <div className="flex-1 overflow-auto bg-[#0f172a] text-[#e2e8f0] p-4" dir="ltr">
            {activeFile?.isBinary ? (
              <div className="h-full flex flex-col items-center justify-center text-center text-[#94a3b8] gap-2 py-16">
                <ImageIcon className="w-8 h-8 opacity-70" />
                <div className="text-[13px] font-medium text-[#e2e8f0]">
                  {activeFile.name}
                </div>
                <div className="text-[12px] tabular-nums">
                  Binary PNG asset · {formatBytes(activeFile.size)}
                </div>
              </div>
            ) : (
              <pre className="text-[12px] leading-6 font-mono whitespace-pre">
                <code>{activeFile?.content}</code>
              </pre>
            )}
          </div>
        </div>
      </div>
    </section>
  );
};
