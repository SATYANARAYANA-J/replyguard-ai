import React, { useState } from 'react';
import { BookOpen, Plus, Trash2, Edit3, Check, X } from 'lucide-react';
import { api } from '../api/client';

const EMPTY_KB = {
  title: '',
  category: 'GENERAL',
  keywords: '',
  content: '',
  active: true,
};

export default function KnowledgeBaseTab({
  activeProfile,
  knowledgeEntries,
  onKnowledgeChanged,
  notify,
}) {
  const [form, setForm] = useState(EMPTY_KB);
  const [editingId, setEditingId] = useState(null);
  const [saving, setSaving] = useState(false);

  if (!activeProfile) {
    return (
      <div className="bg-white border border-slate-200 rounded-xl p-8 text-center text-slate-500">
        Select a workspace profile first.
      </div>
    );
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      if (editingId) {
        await api.updateKnowledge(activeProfile.id, editingId, form);
        notify('Updated knowledge base article.', 'success');
      } else {
        await api.addKnowledge(activeProfile.id, form);
        notify('Added new knowledge base article.', 'success');
      }
      setForm(EMPTY_KB);
      setEditingId(null);
      await onKnowledgeChanged();
    } catch (err) {
      notify(err.message || 'Failed to save knowledge entry', 'error');
    } finally {
      setSaving(false);
    }
  };

  const startEdit = (entry) => {
    setEditingId(entry.id);
    setForm({
      title: entry.title,
      category: entry.category,
      keywords: entry.keywords || '',
      content: entry.content,
      active: entry.active,
    });
  };

  const handleDelete = async (entryId) => {
    try {
      await api.deleteKnowledge(activeProfile.id, entryId);
      notify('Deleted knowledge entry.', 'info');
      if (editingId === entryId) {
        setEditingId(null);
        setForm(EMPTY_KB);
      }
      await onKnowledgeChanged();
    } catch (err) {
      notify(err.message || 'Failed to delete entry', 'error');
    }
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
      <div className="lg:col-span-5 bg-white border border-slate-200 rounded-xl shadow-sm p-5 h-fit">
        <h2 className="text-base font-semibold text-slate-900 flex items-center gap-2 mb-3">
          <Plus className="w-4 h-4 text-indigo-600" />
          {editingId ? `Edit KB-${editingId}` : 'Add Grounding Policy / FAQ'}
        </h2>
        <form onSubmit={handleSubmit} className="space-y-3">
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Title</label>
            <input
              type="text"
              required
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
              placeholder="e.g., SLA & Uptime Guarantee"
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Category</label>
              <input
                type="text"
                required
                value={form.category}
                onChange={(e) => setForm({ ...form, category: e.target.value })}
                placeholder="BILLING, TECHNICAL, RETURNS..."
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700 mb-1">Keywords (comma-sep)</label>
              <input
                type="text"
                value={form.keywords}
                onChange={(e) => setForm({ ...form, keywords: e.target.value })}
                placeholder="sla,uptime,credit"
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700 mb-1">Approved Content</label>
            <textarea
              rows={5}
              required
              value={form.content}
              onChange={(e) => setForm({ ...form, content: e.target.value })}
              placeholder="Exact factual policy text the AI is permitted to cite..."
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <label className="flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
            />
            Active in prompt grounding
          </label>
          <div className="flex items-center gap-2">
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium px-4 py-2"
            >
              <Check className="w-4 h-4" />
              {editingId ? 'Save Changes' : 'Add Entry'}
            </button>
            {editingId && (
              <button
                type="button"
                onClick={() => {
                  setEditingId(null);
                  setForm(EMPTY_KB);
                }}
                className="inline-flex items-center gap-1 rounded-lg border border-slate-300 text-slate-700 text-sm px-3 py-2"
              >
                <X className="w-4 h-4" />
                Cancel
              </button>
            )}
          </div>
        </form>
      </div>

      <div className="lg:col-span-7 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-semibold text-slate-900 flex items-center gap-2">
            <BookOpen className="w-4 h-4 text-indigo-600" />
            Knowledge Base Entries for {activeProfile.name} ({knowledgeEntries.length})
          </h3>
        </div>
        {knowledgeEntries.length === 0 ? (
          <div className="bg-white border border-slate-200 rounded-xl p-8 text-center text-sm text-slate-500">
            No knowledge entries yet. Add policies or FAQs so strict grounding can verify AI citations.
          </div>
        ) : (
          knowledgeEntries.map((k) => (
            <div
              key={k.id}
              className="bg-white border border-slate-200 rounded-xl shadow-sm p-4 space-y-2"
            >
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2 flex-wrap">
                    <span className="text-xs font-mono font-semibold px-2 py-0.5 rounded bg-indigo-50 text-indigo-700 border border-indigo-200">
                      KB-{k.id}
                    </span>
                    <span className="text-sm font-semibold text-slate-900">{k.title}</span>
                    <span className="text-[11px] px-2 py-0.5 rounded bg-slate-100 text-slate-700">
                      {k.category}
                    </span>
                    {!k.active && (
                      <span className="text-[11px] px-2 py-0.5 rounded bg-amber-50 text-amber-700 border border-amber-200">
                        Disabled
                      </span>
                    )}
                  </div>
                  {k.keywords && (
                    <div className="text-[11px] text-slate-500 mt-1">
                      Keywords: <span className="font-mono">{k.keywords}</span>
                    </div>
                  )}
                </div>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => startEdit(k)}
                    className="p-1.5 rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50"
                    title="Edit"
                  >
                    <Edit3 className="w-3.5 h-3.5" />
                  </button>
                  <button
                    type="button"
                    onClick={() => handleDelete(k.id)}
                    className="p-1.5 rounded-lg border border-rose-200 text-rose-600 hover:bg-rose-50"
                    title="Delete"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
              <p className="text-xs text-slate-700 leading-relaxed whitespace-pre-wrap">
                {k.content}
              </p>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
