import { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderGit2 } from 'lucide-react';
import { buildZipBlob } from './lib/zipBuilder';

interface RepoFile {
  path: string;
  content: string;
}

const rawModules = import.meta.glob('/dspace-semantic-search/**/*', {
  query: '?raw',
  import: 'default',
  eager: true,
}) as Record<string, string>;

export default function App() {
  const files = useMemo<RepoFile[]>(() => {
    return Object.entries(rawModules)
      .map(([fullPath, content]) => ({
        path: fullPath.replace(/^\/dspace-semantic-search\//, ''),
        content: typeof content === 'string' ? content : '',
      }))
      .sort((a, b) => a.path.localeCompare(b.path));
  }, []);

  const [selectedPath, setSelectedPath] = useState<string>(
    () =>
      files.find((f) => f.path === 'README.md')?.path ??
      files[0]?.path ??
      ''
  );
  const [copied, setCopied] = useState(false);

  const activeFile = files.find((f) => f.path === selectedPath) ?? files[0];
  const lines = activeFile ? activeFile.content.split('\n') : [];

  const handleCopy = async () => {
    if (!activeFile) return;
    await navigator.clipboard.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  const handleDownloadSingle = () => {
    if (!activeFile) return;
    const blob = new Blob([activeFile.content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = activeFile.path.split('/').pop() || 'file.txt';
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleDownloadZip = () => {
    const zipBlob = buildZipBlob(
      files.map((f) => ({
        name: `dspace-semantic-search/${f.path}`,
        content: f.content,
      }))
    );
    const url = URL.createObjectURL(zipBlob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'dspace-semantic-search-plugin.zip';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900">
      <header className="bg-white border-b border-slate-200">
        <div className="max-w-[1440px] mx-auto flex items-center justify-between gap-8 px-6 py-3.5">
          <div className="flex items-center gap-2.5 min-w-0">
            <FolderGit2 className="h-5 w-5 text-slate-700 shrink-0" />
            <span className="font-display text-base font-bold tracking-tight text-slate-900 whitespace-nowrap">
              dspace-semantic-search
            </span>
          </div>

          <div className="flex items-center gap-3 shrink-0">
            <button
              type="button"
              onClick={handleDownloadZip}
              className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-xs font-medium text-white transition-colors hover:bg-slate-800 whitespace-nowrap shrink-0"
            >
              <Download className="h-3.5 w-3.5" />
              Download Source (.zip)
            </button>
          </div>
        </div>
      </header>

      <div className="flex-1 max-w-[1440px] w-full mx-auto grid grid-cols-1 lg:grid-cols-12">
        <aside className="lg:col-span-4 xl:col-span-3 border-b lg:border-b-0 lg:border-r border-slate-200 bg-white p-4 space-y-3">
          <div className="px-2 text-xs font-semibold text-slate-500">
            Repository Files ({files.length})
          </div>
          <div className="space-y-1">
            {files.map((file) => {
              const isSelected = activeFile?.path === file.path;
              const shortName = file.path.split('/').pop() ?? file.path;
              const dirPath = file.path.slice(
                0,
                Math.max(0, file.path.length - shortName.length - 1)
              );
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`w-full text-left px-2.5 py-2 rounded-md transition-colors flex items-start gap-2.5 ${
                    isSelected
                      ? 'bg-blue-50 text-blue-900'
                      : 'text-slate-700 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <FileCode2
                    className={`h-4 w-4 mt-0.5 shrink-0 ${
                      isSelected ? 'text-blue-700' : 'text-slate-400'
                    }`}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="text-xs font-medium truncate">{shortName}</div>
                    {dirPath && (
                      <div className="text-[11px] font-mono text-slate-500 truncate">
                        {dirPath}
                      </div>
                    )}
                  </div>
                </button>
              );
            })}
          </div>
        </aside>

        <main className="lg:col-span-8 xl:col-span-9 flex flex-col min-w-0 bg-white">
          {activeFile && (
            <>
              <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between border-b border-slate-200 px-5 py-3.5 bg-slate-50/60">
                <div className="font-mono text-xs font-medium text-slate-900 truncate">
                  dspace-semantic-search/{activeFile.path}
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={handleCopy}
                    className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 whitespace-nowrap shrink-0"
                  >
                    {copied ? (
                      <>
                        <Check className="h-3.5 w-3.5 text-emerald-600" />
                        Copied
                      </>
                    ) : (
                      <>
                        <Copy className="h-3.5 w-3.5" />
                        Copy
                      </>
                    )}
                  </button>
                  <button
                    type="button"
                    onClick={handleDownloadSingle}
                    className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 whitespace-nowrap shrink-0"
                  >
                    <Download className="h-3.5 w-3.5" />
                    Save File
                  </button>
                </div>
              </div>

              <div className="bg-slate-950 text-slate-100 overflow-x-auto flex-1">
                <table className="w-full border-collapse text-[12.5px] leading-6 font-mono">
                  <tbody>
                    {lines.map((line, idx) => (
                      <tr key={idx} className="hover:bg-slate-900/60">
                        <td className="select-none text-right pr-4 pl-4 text-slate-600 tabular-nums w-12 align-top">
                          {idx + 1}
                        </td>
                        <td className="pr-6 whitespace-pre text-slate-100">
                          {line || ' '}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </main>
      </div>
    </div>
  );
}
