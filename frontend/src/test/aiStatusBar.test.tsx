import { beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { AiStatus } from "@/features/ai/types";

const service = vi.hoisted(() => ({ getAiStatus: vi.fn(), reindexProject: vi.fn() }));
vi.mock("@/features/ai/services/aiService", () => service);

import { AiStatusBar } from "@/features/ai/components/AiStatusBar";

const ready: AiStatus = {
  enabled: true, keyConfigured: true, vectorIndex: true, chatModel: "gemini-2.5-flash",
  embeddingModel: "gemini-embedding-001", indexedTasks: 9, documents: 1, providerOk: false,
  message: "IA configurada.", lastError: null,
};

describe("AiStatusBar", () => {
  beforeEach(() => vi.clearAllMocks());

  it("explica quando a IA está desabilitada e esconde ações de gestão", async () => {
    service.getAiStatus.mockResolvedValue({ ...ready, enabled: false, message: "IA desabilitada: defina RAG_ENABLED=true." });
    render(<AiStatusBar projectId={1} canManage />);
    expect(await screen.findByText(/IA desabilitada/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /reindexar/i })).not.toBeInTheDocument();
  });

  it("mostra contagens e permite ao gerente reindexar", async () => {
    service.getAiStatus.mockResolvedValue(ready);
    service.reindexProject.mockResolvedValue({ executed: true, indexed: 10, removed: 0, unchanged: 0, message: "ok" });
    render(<AiStatusBar projectId={1} canManage />);
    expect(await screen.findByText(/9 tarefa\(s\) e 1 documento\(s\) indexados/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /reindexar conhecimento/i }));
    await waitFor(() => expect(service.reindexProject).toHaveBeenCalledWith(1));
    expect(await screen.findByText(/10 item\(ns\) indexado\(s\)/)).toBeInTheDocument();
  });

  it("não oferece ações a quem não gerencia", async () => {
    service.getAiStatus.mockResolvedValue(ready);
    render(<AiStatusBar projectId={1} canManage={false} />);
    await screen.findByText(/indexados/);
    expect(screen.queryByRole("button", { name: /testar conexão/i })).not.toBeInTheDocument();
  });
});
