const app = document.getElementById('app');
const statusFilter = document.getElementById('filter-status');
let refreshTimer;

const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]));

const ago = (iso) => {
    const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000);
    if (s < 60) return `${Math.floor(s)}s ago`;
    if (s < 3600) return `${Math.floor(s / 60)}m ago`;
    if (s < 86400) return `${Math.floor(s / 3600)}h ago`;
    return `${Math.floor(s / 86400)}d ago`;
};

const simple = (type) => type.substring(type.lastIndexOf('.') + 1);

async function api(path, options = {}) {
    const res = await fetch(`api/v1${path}`, options);
    if (!res.ok) {
        const body = await res.json().catch(() => ({}));
        throw new Error(body.detail || `${res.status} ${res.statusText}`);
    }
    return res.json();
}

async function renderList() {
    const status = statusFilter.value;
    const page = await api(`/incidents?size=50${status ? `&status=${status}` : ''}`);
    if (page.items.length === 0) {
        app.innerHTML = `<div class="card empty">No incidents${status ? ` with status ${status.toLowerCase()}` : ''} yet.
            Errors your services log will show up here.</div>`;
        return;
    }
    app.innerHTML = `<div class="card"><table>
        <thead><tr><th>Error</th><th class="hide-sm">Service</th><th>Status</th><th class="hide-sm">AI</th>
        <th class="num">Events</th><th class="hide-sm">Last seen</th></tr></thead>
        <tbody>${page.items.map((i) => `
            <tr class="row" data-id="${i.id}">
                <td><div class="type">${esc(simple(i.exceptionType))}</div>
                    <div class="msg">${esc(i.culprit || '')}${i.message ? ' — ' + esc(i.message) : ''}</div></td>
                <td class="hide-sm">${esc(i.service)}</td>
                <td><span class="badge ${i.status}">${i.status.toLowerCase()}</span></td>
                <td class="hide-sm"><span class="badge ${i.analysisStatus}">${i.analysisStatus.toLowerCase()}</span></td>
                <td class="num">${i.occurrences}</td>
                <td class="hide-sm muted">${ago(i.lastSeen)}</td>
            </tr>`).join('')}
        </tbody></table></div>`;
    app.querySelectorAll('tr.row').forEach((tr) =>
        tr.addEventListener('click', () => { location.hash = `#/incidents/${tr.dataset.id}`; }));
}

function codeBlock(code) {
    return `<pre>${esc(code).split('\n').map((line) =>
        line.startsWith('→') ? `<span class="marked">${line}</span>` : line).join('\n')}</pre>`;
}

function diffBlock(patch) {
    return `<pre>${esc(patch).split('\n').map((line) => {
        if (line.startsWith('+') && !line.startsWith('+++')) return `<span class="diff-add">${line}</span>`;
        if (line.startsWith('-') && !line.startsWith('---')) return `<span class="diff-del">${line}</span>`;
        return line;
    }).join('\n')}</pre>`;
}

function analysisCard(incident, analysis) {
    if (!analysis) {
        const text = {
            PENDING: 'Waiting for analysis…', RUNNING: 'The AI is reading the code…',
            FAILED: 'The analysis failed. Check that the model is reachable, then run it again.',
            DISABLED: 'AI analysis is turned off. Configure Ollama or OpenAI to enable it.'
        }[incident.analysisStatus] || '';
        return `<div class="card"><h2>Root cause</h2><p class="muted">${text}</p></div>`;
    }
    const suspect = analysis.suspectFile
        ? `${analysis.suspectFile}${analysis.suspectLine ? ':' + analysis.suspectLine : ''}`
        : analysis.suspectMethod;
    return `<div class="card analysis">
        <div class="head"><h2>Root cause</h2>
            <div><span class="badge ${analysis.confidence}">${esc((analysis.confidence || '').toLowerCase())} confidence</span>
            ${analysis.category ? `<span class="badge DISABLED">${esc(analysis.category.toLowerCase().replace('_', ' '))}</span>` : ''}</div>
        </div>
        <p><strong>${esc(analysis.summary)}</strong></p>
        <p>${esc(analysis.rootCause)}</p>
        ${suspect ? `<p><span class="label">Where</span><br><code>${esc(suspect)}</code></p>` : ''}
        ${analysis.suggestedFix ? `<p><span class="label">Suggested fix</span><br>${esc(analysis.suggestedFix)}</p>` : ''}
        ${analysis.patch ? `<div class="label">Patch</div>${diffBlock(analysis.patch)}` : ''}
        ${analysis.evidence ? `<details style="margin-top:12px"><summary>Code the AI looked at</summary>${codeBlock(analysis.evidence)}</details>` : ''}
        <p class="muted" style="margin:12px 0 0;font-size:12px">${esc(analysis.model || '')} · ${analysis.durationMs ?? '?'} ms · ${ago(analysis.createdAt)}</p>
    </div>`;
}

async function renderIncident(id) {
    const { incident: i, occurrences, analyses } = await api(`/incidents/${id}`);
    const latest = occurrences[0];
    app.innerHTML = `
        <p><a href="#/">← All incidents</a></p>
        <div class="card">
            <div class="head">
                <div><h1>${esc(simple(i.exceptionType))}</h1>
                    <div class="msg">${esc(i.exceptionType)}${i.message ? ': ' + esc(i.message) : ''}</div></div>
                <div class="actions">
                    ${i.status === 'OPEN' ? '<button data-action="acknowledge">Acknowledge</button>' : ''}
                    ${i.status !== 'RESOLVED' ? '<button data-action="resolve">Mark resolved</button>' : '<button data-action="reopen">Reopen</button>'}
                    <button class="primary" data-action="analyze">Analyse again</button>
                </div>
            </div>
            <div class="facts">
                <div><b>Status</b><span class="badge ${i.status}">${i.status.toLowerCase()}</span></div>
                <div><b>Service</b>${esc(i.service)}</div>
                <div><b>Where</b><code>${esc(i.culprit || 'unknown')}</code></div>
                <div><b>Events</b>${i.occurrences}</div>
                <div><b>First seen</b>${ago(i.firstSeen)}</div>
                <div><b>Last seen</b>${ago(i.lastSeen)}</div>
            </div>
        </div>
        ${analysisCard(i, analyses[0])}
        ${latest ? `<div class="card"><h2>Latest stack trace</h2><pre>${esc(latest.stackTrace)}</pre></div>` : ''}
        ${latest && latest.recentLogs ? `<div class="card"><h2>Logs just before the error</h2><pre>${esc(latest.recentLogs)}</pre></div>` : ''}`;

    app.querySelectorAll('button[data-action]').forEach((b) => b.addEventListener('click', async () => {
        b.disabled = true;
        const original = b.textContent;
        if (b.dataset.action === 'analyze') b.textContent = 'Analysing…';
        try {
            await api(`/incidents/${id}/${b.dataset.action}`, { method: 'POST' });
            await renderIncident(id);
        } catch (e) {
            alert(e.message);
            b.disabled = false;
            b.textContent = original;
        }
    }));
    return i;
}

async function route() {
    clearTimeout(refreshTimer);
    const match = location.hash.match(/^#\/incidents\/(\d+)/);
    try {
        if (match) {
            const incident = await renderIncident(match[1]);
            // keep polling while the AI is still working
            if (['PENDING', 'RUNNING'].includes(incident.analysisStatus)) {
                refreshTimer = setTimeout(route, 3000);
            }
        } else {
            await renderList();
            refreshTimer = setTimeout(route, 10000);
        }
    } catch (e) {
        app.innerHTML = `<div class="card empty">Could not load: ${esc(e.message)}</div>`;
    }
}

statusFilter.addEventListener('change', () => { location.hash = '#/'; route(); });
window.addEventListener('hashchange', route);
route();
