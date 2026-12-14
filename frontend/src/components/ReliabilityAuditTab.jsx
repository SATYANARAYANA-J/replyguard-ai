import React from 'react';
import { Activity, RefreshCw, Shield, Database, RotateCcw } from 'lucide-react';
import { api } from '../api/client';

const SEVERITY_STYLE = {
  INFO: 'bg-slate-100 text-slate-700',
  WARN: 'bg-amber-50 text-amber-800 border border-amber-200',
  ERROR: 'bg-rose-50 text-rose-700 border border-rose-200',
};

export default function ReliabilityAuditTab({
  activeProfile,
  resilience,
  onResilienceChanged,
  notify,
}) {
  const handleResetBreaker = async () => {
    try {
      await api.resetCircuitBreaker(activeProfile?.id);
      await onResilienceChanged();
      notify('Circuit breaker manually reset to CLOSED.', 'success');
    } catch (err) {
      notify(err.message || 'Failed to reset circuit breaker', 'error');
    }
  };

  const cbState = resilience?.circuitBreakerState || 'UNKNOWN';
  const cbStyle =
    cbState === 'CLOSED'
      ? 'text-emerald-700 bg-emerald-50 border-emerald-200'
      : cbState === 'HALF_OPEN'
      ? 'text-amber-800 bg-amber-50 border-amber-200'
      : 'text-rose-700 bg-rose-50 border-rose-200';

  return (
    <div className="space-y-6">
      {/* Top Status Cards */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5 space-y-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              Gemini Circuit Breaker
            </span>
            <Shield className="w-4 h-4 text-indigo-600" />
          </div>
          <div className="flex items-center justify-between">
            <span className={`px-3 py-1 rounded-full text-xs font-bold border ${cbStyle}`}>
              {cbState}
            </span>
            <button
              type="button"
              onClick={handleResetBreaker}
              className="inline-flex items-center gap-1 text-xs px-2.5 py-1.5 rounded-lg border border-slate-200 hover:bg-slate-50 text-slate-700"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset
            </button>
          </div>
          <div className="text-xs text-slate-600">
            Failures: <strong>{resilience?.consecutiveFailures ?? 0}</strong> /{' '}
            {resilience?.failureThreshold ?? 3}
            {resilience?.lastFailureReason && (
              <div className="text-rose-600 mt-1 truncate" title={resilience.lastFailureReason}>
                Last error: {resilience.lastFailureReason}
              </div>
            )}
          </div>
        </div>

        <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5 space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              AI Provider &amp; Rate Caps
            </span>
            <Activity className="w-4 h-4 text-indigo-600" />
          </div>
          <div className="text-sm font-semibold text-slate-900">
            {resilience?.geminiApiKeyConfigured
              ? 'Server GEMINI_API_KEY Active'
              : 'Offline Fallback (No Server Key)'}
          </div>
          <div className="text-xs text-slate-600 space-y-0.5">
            <div>Default Model: <span className="font-mono">{resilience?.defaultModel}</span></div>
            <div>Rate Limit: <strong>{resilience?.rateLimitPerMinute}</strong> req/min per workspace</div>
            <div>Max Input Budget: <strong>{resilience?.maxInputChars}</strong> chars</div>
          </div>
        </div>

        <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5 space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
              Persistence Profiles
            </span>
            <Database className="w-4 h-4 text-indigo-600" />
          </div>
          <div className="text-sm font-semibold text-slate-900">
            H2 Default · MySQL Profile Ready
          </div>
          <p className="text-xs text-slate-600">
            Runs out-of-the-box on H2 (<code className="font-mono">./data/aireplydb</code>). Switch to MySQL via{' '}
            <code className="font-mono">--spring.profiles.active=mysql</code>.
          </p>
        </div>
      </div>

      {/* Audit Event Log */}
      <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5">
        <div className="flex items-center justify-between mb-4">
          <div>
            <h3 className="text-base font-semibold text-slate-900">
              Audit Trail &amp; Failure-Mode Telemetry
            </h3>
            <p className="text-xs text-slate-500">
              Every guardrail trigger, circuit breaker trip, idempotency replay, and human approval is logged here.
            </p>
          </div>
          <button
            type="button"
            onClick={onResilienceChanged}
            className="inline-flex items-center gap-1.5 text-xs px-3 py-1.5 rounded-lg border border-slate-200 hover:bg-slate-50"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Refresh
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-slate-200 text-[11px] uppercase tracking-wide text-slate-500">
                <th className="py-2 pr-3">Time</th>
                <th className="py-2 pr-3">Severity</th>
                <th className="py-2 pr-3">Event Type</th>
                <th className="py-2 pr-3">Ticket</th>
                <th className="py-2">Detail</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs">
              {(resilience?.recentAuditEvents || []).map((ev) => (
                <tr key={ev.id} className="hover:bg-slate-50">
                  <td className="py-2 pr-3 text-slate-500 whitespace-nowrap">
                    {new Date(ev.createdAt).toLocaleTimeString()}
                  </td>
                  <td className="py-2 pr-3">
                    <span
                      className={`px-2 py-0.5 rounded text-[11px] font-semibold ${
                        SEVERITY_STYLE[ev.severity] || 'bg-slate-100 text-slate-700'
                      }`}
                    >
                      {ev.severity}
                    </span>
                  </td>
                  <td className="py-2 pr-3 font-mono font-medium text-slate-800 whitespace-nowrap">
                    {ev.eventType}
                  </td>
                  <td className="py-2 pr-3 text-slate-600">
                    {ev.ticketId ? `#${ev.ticketId}` : '—'}
                  </td>
                  <td className="py-2 text-slate-700">{ev.message}</td>
                </tr>
              ))}
              {(!resilience?.recentAuditEvents || resilience.recentAuditEvents.length === 0) && (
                <tr>
                  <td colSpan={5} className="py-6 text-center text-slate-500">
                    No audit events recorded yet.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
