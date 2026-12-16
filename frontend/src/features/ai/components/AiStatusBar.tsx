import { useCallback, useEffect, useState } from "react";
import { CircleAlert, CircleCheck, LoaderCircle, RefreshCw, Stethoscope } from "lucide-react";
import { getErrorMessage } from "@/lib/apiError";
import util from "@/lib/util.json";
import { smallButtonClass } from "@/components/ui";
import { getAiStatus, reindexProject } from "../services/aiService";
import type { AiStatus } from "../types";

const t = util.ai.status;

/**
 * Mostra se a IA está de fato operacional (chave, modelos, índice) e permite ao gerente
 * testar a conexão e reindexar o conhecimento do projeto. Evita o "a IA não responde" sem explicação.
 */
export function AiStatusBar({ projectId, canManage }: { projectId: number; canManage: boolean }) {
  const [status, setStatus] = useState<AiStatus | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState<"test" | "reindex" | null>(null);
  const [info, setInfo] = useState("");

  const load = useCallback(
    async (test = false) => {
      setError("");
      try {
        setStatus(await getAiStatus(projectId, test));
      } catch (e) {
        setError(getErrorMessage(e, t.loadFailed));
      }
    },
    [projectId],
  );

  useEffect(() => {
    void load();
  }, [load]);

  const runTest = async () => {
    setBusy("test");
    setInfo("");
    await load(true);
    setBusy(null);
  };

  const runReindex = async () => {
    setBusy("reindex");
    setInfo("");
    try {
      const result = await reindexProject(projectId);
      setInfo(
        result.executed
          ? t.reindexDone
              .replace("{indexed}", String(result.indexed))
              .replace("{removed}", String(result.removed))
              .replace("{unchanged}", String(result.unchanged))
          : result.message,
      );
      await load();
    } catch (e) {
      setInfo(getErrorMessage(e, t.reindexFailed));
    } finally {
      setBusy(null);
    }
  };

  if (error) {
    return (
      <p role="status" className="border-b border-slate-100 px-5 py-2 text-xs text-slate-500">
        {error}
      </p>
    );
  }
  if (!status) return null;

  const ready = status.enabled && status.keyConfigured && (status.providerOk || busy !== "test");
  const problem = !status.enabled || !status.keyConfigured || (!status.providerOk && Boolean(status.lastError));

  return (
    <div className="border-b border-slate-100 px-5 py-3 text-xs text-slate-600" aria-label={t.title}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className={`flex items-center gap-1.5 font-medium ${problem ? "text-amber-700" : "text-emerald-700"}`}>
          {problem ? <CircleAlert className="size-4" aria-hidden="true" /> : <CircleCheck className="size-4" aria-hidden="true" />}
          {ready && !problem ? t.ready : t.notReady}: {status.message}
        </p>
        {canManage && status.enabled && status.keyConfigured && (
          <div className="flex gap-2">
            <button type="button" onClick={runTest} disabled={busy !== null} className={smallButtonClass}>
              {busy === "test" ? <LoaderCircle className="size-3 animate-spin" /> : <Stethoscope className="size-3" />}
              {busy === "test" ? t.testing : t.test}
            </button>
            <button type="button" onClick={runReindex} disabled={busy !== null} className={smallButtonClass}>
              {busy === "reindex" ? <LoaderCircle className="size-3 animate-spin" /> : <RefreshCw className="size-3" />}
              {busy === "reindex" ? t.reindexing : t.reindex}
            </button>
          </div>
        )}
      </div>
      {status.enabled && status.keyConfigured && (
        <p className="mt-1 text-slate-500">
          {t.indexed.replace("{tasks}", String(status.indexedTasks)).replace("{docs}", String(status.documents))} ·{" "}
          {t.models.replace("{chat}", status.chatModel).replace("{embedding}", status.embeddingModel)}
          {!status.vectorIndex && ` · ${t.noVector}`}
        </p>
      )}
      {status.lastError && canManage && (
        <p className="mt-1 break-words text-amber-700">{t.lastError.replace("{error}", status.lastError)}</p>
      )}
      {info && (
        <p role="status" className="mt-1 text-slate-700">
          {info}
        </p>
      )}
    </div>
  );
}
