import React from 'react';

const STATUS_STYLES = {
  DRAFT_READY: 'bg-sky-50 text-sky-700 border-sky-200',
  NEEDS_HUMAN_REVIEW: 'bg-amber-50 text-amber-800 border-amber-200',
  ESCALATED: 'bg-rose-50 text-rose-700 border-rose-200',
  FALLBACK_USED: 'bg-violet-50 text-violet-700 border-violet-200',
  APPROVED_SENT: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REJECTED: 'bg-slate-100 text-slate-600 border-slate-300',
};

const TRACE_STYLES = {
  PASS: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  WARN: 'bg-amber-50 text-amber-800 border-amber-200',
  TRIGGERED: 'bg-rose-50 text-rose-700 border-rose-200',
};

export function DecisionBadge({ status }) {
  const cls = STATUS_STYLES[status] || 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold border ${cls}`}>
      {status?.replaceAll('_', ' ')}
    </span>
  );
}

export function TraceBadge({ status }) {
  const cls = TRACE_STYLES[status] || 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span className={`inline-flex items-center px-2 py-0.5 rounded text-[11px] font-semibold border ${cls}`}>
      {status}
    </span>
  );
}

export function FlagBadge({ flag }) {
  return (
    <span className="inline-flex items-center px-2 py-0.5 rounded-md text-[11px] font-medium bg-rose-50 text-rose-700 border border-rose-200">
      {flag}
    </span>
  );
}
