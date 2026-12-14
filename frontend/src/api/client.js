const BASE = '/api';

async function request(path, options = {}) {
  const res = await fetch(`${BASE}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {}),
    },
    ...options,
  });

  if (res.status === 204) {
    return null;
  }

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { message: text };
  }

  if (!res.ok) {
    const err = new Error(data?.message || `HTTP ${res.status}`);
    err.status = res.status;
    err.errorCode = data?.errorCode;
    err.fieldErrors = data?.fieldErrors;
    throw err;
  }

  return data;
}

export const api = {
  listProfiles: () => request('/profiles'),
  createProfile: (payload) => request('/profiles', { method: 'POST', body: JSON.stringify(payload) }),
  updateProfile: (id, payload) => request(`/profiles/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteProfile: (id) => request(`/profiles/${id}`, { method: 'DELETE' }),
  exportProfileBundle: (id) => request(`/profiles/${id}/export`),
  importProfileBundle: (bundle) => request('/profiles/import', { method: 'POST', body: JSON.stringify(bundle) }),

  listKnowledge: (profileId) => request(`/profiles/${profileId}/knowledge`),
  addKnowledge: (profileId, payload) => request(`/profiles/${profileId}/knowledge`, { method: 'POST', body: JSON.stringify(payload) }),
  updateKnowledge: (profileId, entryId, payload) =>
    request(`/profiles/${profileId}/knowledge/${entryId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteKnowledge: (profileId, entryId) =>
    request(`/profiles/${profileId}/knowledge/${entryId}`, { method: 'DELETE' }),

  listTickets: (profileId) => request(`/tickets${profileId ? `?profileId=${profileId}` : ''}`),
  generateReply: (payload) => request('/tickets/generate', { method: 'POST', body: JSON.stringify(payload) }),
  reviewTicket: (ticketId, payload) => request(`/tickets/${ticketId}/review`, { method: 'POST', body: JSON.stringify(payload) }),

  getResilienceStatus: (profileId) => request(`/resilience/status${profileId ? `?profileId=${profileId}` : ''}`),
  resetCircuitBreaker: (profileId) =>
    request(`/resilience/circuit-breaker/reset${profileId ? `?profileId=${profileId}` : ''}`, { method: 'POST' }),
};
