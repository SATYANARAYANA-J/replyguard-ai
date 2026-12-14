import React, { useCallback, useEffect, useState } from 'react';
import { Bot, Inbox, Sliders, BookOpen, ShieldCheck } from 'lucide-react';
import { api } from './api/client';
import InboxStudioTab from './components/InboxStudioTab';
import ConfigureProfileTab from './components/ConfigureProfileTab';
import KnowledgeBaseTab from './components/KnowledgeBaseTab';
import ReliabilityAuditTab from './components/ReliabilityAuditTab';

const TABS = [
  { id: 'inbox', label: 'Reply Studio & Inbox', icon: Inbox },
  { id: 'configure', label: 'Plug & Configure', icon: Sliders },
  { id: 'knowledge', label: 'Knowledge Base', icon: BookOpen },
  { id: 'reliability', label: 'Reliability & Audit', icon: ShieldCheck },
];

export default function App() {
  const [activeTab, setActiveTab] = useState('inbox');
  const [profiles, setProfiles] = useState([]);
  const [activeProfileId, setActiveProfileId] = useState(null);
  const [tickets, setTickets] = useState([]);
  const [knowledgeEntries, setKnowledgeEntries] = useState([]);
  const [resilience, setResilience] = useState(null);
  const [toast, setToast] = useState(null);
  const [loadingError, setLoadingError] = useState(null);

  const notify = useCallback((message, type = 'info') => {
    setToast({ message, type, id: Date.now() });
    setTimeout(() => {
      setToast((curr) => (curr && Date.now() - curr.id >= 3800 ? null : curr));
    }, 4000);
  }, []);

  const loadProfiles = useCallback(async (preferredId = null) => {
    try {
      const list = await api.listProfiles();
      setProfiles(list);
      setLoadingError(null);
      if (list.length === 0) {
        setActiveProfileId(null);
      } else if (preferredId && list.some((p) => p.id === preferredId)) {
        setActiveProfileId(preferredId);
      } else {
        setActiveProfileId((prev) =>
          prev && list.some((p) => p.id === prev) ? prev : list[0].id
        );
      }
    } catch (err) {
      setLoadingError(
        err.message || 'Could not reach Spring Boot backend on http://localhost:8080'
      );
    }
  }, []);

  const loadWorkspaceData = useCallback(async (profileId) => {
    if (!profileId) {
      setTickets([]);
      setKnowledgeEntries([]);
      return;
    }
    try {
      const [tList, kList, resStatus] = await Promise.all([
        api.listTickets(profileId),
        api.listKnowledge(profileId),
        api.getResilienceStatus(profileId),
      ]);
      setTickets(tList);
      setKnowledgeEntries(kList);
      setResilience(resStatus);
    } catch (err) {
      notify(err.message || 'Failed to load workspace data', 'error');
    }
  }, [notify]);

  const refreshResilience = useCallback(async () => {
    try {
      const status = await api.getResilienceStatus(activeProfileId);
      setResilience(status);
    } catch {
      // ignore transient poll error
    }
  }, [activeProfileId]);

  useEffect(() => {
    loadProfiles();
  }, [loadProfiles]);

  useEffect(() => {
    loadWorkspaceData(activeProfileId);
  }, [activeProfileId, loadWorkspaceData]);

  const activeProfile = profiles.find((p) => p.id === activeProfileId) || null;

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      {/* Top Bar */}
      <header className="bg-white border-b border-slate-200 sticky top-0 z-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-indigo-600 text-white flex items-center justify-center shadow-sm">
              <Bot className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-base font-bold text-slate-900 leading-tight">
                ReplyGuard AI
              </h1>
              <p className="text-[11px] text-slate-500">
                Plug-and-Configure Email &amp; Support Assistant · Spring Boot + Gemini
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            {/* Workspace Switcher */}
            <div className="flex items-center gap-2">
              <span className="text-xs font-medium text-slate-500">Workspace:</span>
              <select
                value={activeProfileId || ''}
                onChange={(e) => setActiveProfileId(Number(e.target.value))}
                className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-800 focus:outline-none focus:ring-2 focus:ring-indigo-500"
              >
                {profiles.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} ({p.tone})
                  </option>
                ))}
              </select>
            </div>

            {/* Live Resilience Pill */}
            {resilience && (
              <div className="flex items-center gap-2 text-xs px-3 py-1.5 rounded-full border border-slate-200 bg-slate-50">
                <span
                  className={`w-2 h-2 rounded-full ${
                    resilience.circuitBreakerState === 'CLOSED'
                      ? 'bg-emerald-500'
                      : resilience.circuitBreakerState === 'HALF_OPEN'
                      ? 'bg-amber-500'
                      : 'bg-rose-500'
                  }`}
                />
                <span className="font-medium text-slate-700">
                  CB: {resilience.circuitBreakerState}
                </span>
                <span className="text-slate-300">|</span>
                <span className="text-slate-600">
                  {resilience.geminiApiKeyConfigured ? 'Gemini Live Ready' : 'Fallback Ready'}
                </span>
              </div>
            )}
          </div>
        </div>

        {/* Tab Bar */}
        <div className="max-w-7xl mx-auto px-4 sm:px-6 flex gap-1 overflow-x-auto">
          {TABS.map((tab) => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex items-center gap-2 px-4 py-2.5 text-sm font-medium border-b-2 transition whitespace-nowrap ${
                  active
                    ? 'border-indigo-600 text-indigo-600'
                    : 'border-transparent text-slate-600 hover:text-slate-900'
                }`}
              >
                <Icon className="w-4 h-4" />
                {tab.label}
              </button>
            );
          })}
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
        {loadingError && (
          <div className="mb-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
            <strong>Backend Connection Issue:</strong> {loadingError}. Ensure the Spring Boot server is running on port 8080.
          </div>
        )}

        {activeTab === 'inbox' && (
          <InboxStudioTab
            activeProfile={activeProfile}
            tickets={tickets}
            onTicketsChanged={() => loadWorkspaceData(activeProfileId)}
            onResilienceChanged={refreshResilience}
            notify={notify}
          />
        )}

        {activeTab === 'configure' && (
          <ConfigureProfileTab
            activeProfile={activeProfile}
            onProfilesReload={loadProfiles}
            notify={notify}
          />
        )}

        {activeTab === 'knowledge' && (
          <KnowledgeBaseTab
            activeProfile={activeProfile}
            knowledgeEntries={knowledgeEntries}
            onKnowledgeChanged={() => loadWorkspaceData(activeProfileId)}
            notify={notify}
          />
        )}

        {activeTab === 'reliability' && (
          <ReliabilityAuditTab
            activeProfile={activeProfile}
            resilience={resilience}
            onResilienceChanged={refreshResilience}
            notify={notify}
          />
        )}
      </main>

      {/* Toast Notification */}
      {toast && (
        <div className="fixed bottom-5 right-5 z-50 max-w-md rounded-xl shadow-lg border px-4 py-3 text-sm font-medium bg-slate-900 text-white border-slate-700">
          {toast.message}
        </div>
      )}
    </div>
  );
}
