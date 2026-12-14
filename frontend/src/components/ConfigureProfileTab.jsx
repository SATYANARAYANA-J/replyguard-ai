import React, { useEffect, useState } from 'react';
import { Plus, Save, Download, Upload, Trash2 } from 'lucide-react';
import { api } from '../api/client';

const EMPTY_FORM = {
  name: '',
  slug: '',
  domainDescription: '',
  defaultLanguage: 'English',
  tone: 'PROFESSIONAL',
  brandVoiceGuidelines: '',
  signature: '',
  modelName: 'gemini-2.5-flash',
  temperature: 0.2,
  maxOutputTokens: 700,
  confidenceThreshold: 0.72,
  escalationKeywords: 'refund,chargeback,lawsuit,attorney,gdpr,breach',
  forbiddenClaims: 'guaranteed refund,we admit legal liability',
  autoSendEnabled: false,
  piiRedactionEnabled: true,
  strictGroundingRequired: true,
  fallbackTemplate:
    'Thank you for contacting our support team. A specialist is reviewing your request and will reply shortly.',
  active: true,
};

export default function ConfigureProfileTab({ activeProfile, onProfilesReload, notify }) {
  const [mode, setMode] = useState('edit'); // 'edit' | 'create'
  const [form, setForm] = useState(EMPTY_FORM);
  const [saving, setSaving] = useState(false);
  const [importText, setImportText] = useState('');
  const [exportedJson, setExportedJson] = useState('');

  useEffect(() => {
    if (mode === 'edit' && activeProfile) {
      setForm({
        name: activeProfile.name || '',
        slug: activeProfile.slug || '',
        domainDescription: activeProfile.domainDescription || '',
        defaultLanguage: activeProfile.defaultLanguage || 'English',
        tone: activeProfile.tone || 'PROFESSIONAL',
        brandVoiceGuidelines: activeProfile.brandVoiceGuidelines || '',
        signature: activeProfile.signature || '',
        modelName: activeProfile.modelName || 'gemini-2.5-flash',
        temperature: activeProfile.temperature ?? 0.2,
        maxOutputTokens: activeProfile.maxOutputTokens ?? 700,
        confidenceThreshold: activeProfile.confidenceThreshold ?? 0.72,
        escalationKeywords: activeProfile.escalationKeywords || '',
        forbiddenClaims: activeProfile.forbiddenClaims || '',
        autoSendEnabled: Boolean(activeProfile.autoSendEnabled),
        piiRedactionEnabled: Boolean(activeProfile.piiRedactionEnabled),
        strictGroundingRequired: Boolean(activeProfile.strictGroundingRequired),
        fallbackTemplate: activeProfile.fallbackTemplate || '',
        active: activeProfile.active ?? true,
      });
    }
  }, [activeProfile, mode]);

  const startCreate = () => {
    setMode('create');
    setForm(EMPTY_FORM);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      let saved;
      if (mode === 'create') {
        saved = await api.createProfile(form);
        notify(`Created workspace profile "${saved.name}".`, 'success');
        setMode('edit');
      } else {
        saved = await api.updateProfile(activeProfile.id, form);
        notify(`Saved configuration for "${saved.name}".`, 'success');
      }
      await onProfilesReload(saved.id);
    } catch (err) {
      notify(err.message || 'Failed to save profile', 'error');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!activeProfile) return;
    if (!window.confirm(`Delete workspace "${activeProfile.name}" and its KB/tickets?`)) return;
    try {
      await api.deleteProfile(activeProfile.id);
      notify(`Deleted workspace "${activeProfile.name}".`, 'info');
      await onProfilesReload(null);
    } catch (err) {
      notify(err.message || 'Failed to delete profile', 'error');
    }
  };

  const handleExport = async () => {
    if (!activeProfile) return;
    try {
      const bundle = await api.exportProfileBundle(activeProfile.id);
      setExportedJson(JSON.stringify(bundle, null, 2));
      notify('Exported plug-and-configure JSON bundle (profile + KB entries).', 'success');
    } catch (err) {
      notify(err.message || 'Export failed', 'error');
    }
  };

  const handleImport = async () => {
    try {
      const parsed = JSON.parse(importText);
      const created = await api.importProfileBundle(parsed);
      setImportText('');
      setMode('edit');
      await onProfilesReload(created.id);
      notify(`Imported workspace "${created.name}" with ${created.knowledgeCount} KB entries.`, 'success');
    } catch (err) {
      notify(err.message || 'Invalid JSON bundle or import failed', 'error');
    }
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <div className="lg:col-span-8 bg-white border border-slate-200 rounded-xl shadow-sm p-6">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-4 mb-5">
          <div>
            <h2 className="text-lg font-semibold text-slate-900">
              {mode === 'create'
                ? 'Plug In New Assistant Workspace'
                : `Configure Workspace: ${activeProfile?.name || ''}`}
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              Customize persona, Gemini parameters, escalation triggers, and safety guardrails without code changes.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={mode === 'create' ? () => setMode('edit') : startCreate}
              className="inline-flex items-center gap-1.5 text-xs font-medium px-3 py-2 rounded-lg border border-indigo-200 bg-indigo-50 text-indigo-700 hover:bg-indigo-100"
            >
              <Plus className="w-3.5 h-3.5" />
              {mode === 'create' ? 'Back to Active Profile' : 'New Workspace'}
            </button>
            {mode === 'edit' && activeProfile && (
              <button
                type="button"
                onClick={handleDelete}
                className="inline-flex items-center gap-1 text-xs font-medium px-3 py-2 rounded-lg border border-rose-200 text-rose-700 hover:bg-rose-50"
              >
                <Trash2 className="w-3.5 h-3.5" />
                Delete
              </button>
            )}
          </div>
        </div>

        <form onSubmit={handleSave} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Workspace Name</label>
              <input
                type="text"
                required
                value={form.name}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Slug (lowercase-hyphen)</label>
              <input
                type="text"
                required
                pattern="^[a-z0-9-]+$"
                value={form.slug}
                onChange={(e) => setForm({ ...form, slug: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Business Domain Description</label>
            <input
              type="text"
              value={form.domainDescription}
              onChange={(e) => setForm({ ...form, domainDescription: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Tone Preset</label>
              <select
                value={form.tone}
                onChange={(e) => setForm({ ...form, tone: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="PROFESSIONAL">PROFESSIONAL</option>
                <option value="FRIENDLY">FRIENDLY</option>
                <option value="EMPATHETIC">EMPATHETIC</option>
                <option value="CONCISE">CONCISE</option>
                <option value="FORMAL">FORMAL</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Language</label>
              <input
                type="text"
                required
                value={form.defaultLanguage}
                onChange={(e) => setForm({ ...form, defaultLanguage: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Gemini Model</label>
              <input
                type="text"
                required
                value={form.modelName}
                onChange={(e) => setForm({ ...form, modelName: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">
                Temperature ({form.temperature})
              </label>
              <input
                type="range"
                min="0"
                max="1"
                step="0.05"
                value={form.temperature}
                onChange={(e) => setForm({ ...form, temperature: parseFloat(e.target.value) })}
                className="w-full"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">
                Confidence Threshold ({(form.confidenceThreshold * 100).toFixed(0)}%)
              </label>
              <input
                type="range"
                min="0.3"
                max="0.95"
                step="0.02"
                value={form.confidenceThreshold}
                onChange={(e) => setForm({ ...form, confidenceThreshold: parseFloat(e.target.value) })}
                className="w-full"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Max Output Tokens</label>
              <input
                type="number"
                min="100"
                max="4096"
                value={form.maxOutputTokens}
                onChange={(e) => setForm({ ...form, maxOutputTokens: parseInt(e.target.value || '700', 10) })}
                className="w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Brand Voice Guidelines</label>
              <textarea
                rows={3}
                value={form.brandVoiceGuidelines}
                onChange={(e) => setForm({ ...form, brandVoiceGuidelines: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Reply Signature</label>
              <textarea
                rows={3}
                value={form.signature}
                onChange={(e) => setForm({ ...form, signature: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">
                Escalation Keywords (comma-separated)
              </label>
              <textarea
                rows={2}
                value={form.escalationKeywords}
                onChange={(e) => setForm({ ...form, escalationKeywords: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs font-mono"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">
                Forbidden Claims (comma-separated)
              </label>
              <textarea
                rows={2}
                value={form.forbiddenClaims}
                onChange={(e) => setForm({ ...form, forbiddenClaims: e.target.value })}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-xs font-mono"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">
              Safe Fallback Template (used when Gemini is offline or quarantined)
            </label>
            <textarea
              rows={2}
              value={form.fallbackTemplate}
              onChange={(e) => setForm({ ...form, fallbackTemplate: e.target.value })}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 bg-slate-50 border border-slate-200 rounded-lg p-3">
            <label className="flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={form.piiRedactionEnabled}
                onChange={(e) => setForm({ ...form, piiRedactionEnabled: e.target.checked })}
              />
              PII Redaction Enabled
            </label>
            <label className="flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={form.strictGroundingRequired}
                onChange={(e) => setForm({ ...form, strictGroundingRequired: e.target.checked })}
              />
              Strict KB Grounding
            </label>
            <label className="flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
              <input
                type="checkbox"
                checked={form.autoSendEnabled}
                onChange={(e) => setForm({ ...form, autoSendEnabled: e.target.checked })}
              />
              Auto-Send (only if 0 flags)
            </label>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="inline-flex items-center gap-2 rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium px-5 py-2.5"
          >
            <Save className="w-4 h-4" />
            {saving ? 'Saving...' : mode === 'create' ? 'Create Workspace' : 'Save Workspace Config'}
          </button>
        </form>
      </div>

      {/* Plug-and-Play JSON Bundle Import / Export */}
      <div className="lg:col-span-4 space-y-6">
        <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5 space-y-3">
          <h3 className="text-sm font-semibold text-slate-900">
            Portable Profile Bundle (Export / Import)
          </h3>
          <p className="text-xs text-slate-500">
            Export an entire workspace (settings + KB policies) as JSON and plug it into any instance.
          </p>
          <button
            type="button"
            onClick={handleExport}
            disabled={!activeProfile}
            className="w-full inline-flex items-center justify-center gap-2 rounded-lg border border-slate-300 hover:bg-slate-50 text-xs font-medium px-3 py-2"
          >
            <Download className="w-4 h-4" />
            Export Active Profile JSON
          </button>
          {exportedJson && (
            <textarea
              readOnly
              rows={8}
              value={exportedJson}
              className="w-full rounded-lg border border-slate-200 bg-slate-50 p-2 text-[11px] font-mono"
            />
          )}
        </div>

        <div className="bg-white border border-slate-200 rounded-xl shadow-sm p-5 space-y-3">
          <h3 className="text-sm font-semibold text-slate-900">Import Profile JSON</h3>
          <textarea
            rows={7}
            placeholder='Paste exported { "profile": {...}, "knowledgeEntries": [...] } JSON here'
            value={importText}
            onChange={(e) => setImportText(e.target.value)}
            className="w-full rounded-lg border border-slate-300 p-2 text-[11px] font-mono"
          />
          <button
            type="button"
            disabled={!importText.trim()}
            onClick={handleImport}
            className="w-full inline-flex items-center justify-center gap-2 rounded-lg bg-slate-900 hover:bg-slate-800 disabled:opacity-50 text-white text-xs font-medium px-3 py-2"
          >
            <Upload className="w-4 h-4" />
            Import &amp; Activate Workspace
          </button>
        </div>
      </div>
    </div>
  );
}
