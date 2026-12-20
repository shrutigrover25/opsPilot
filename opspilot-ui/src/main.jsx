import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

function App() {
  const [incidents, setIncidents] = useState([]);
  const [error, setError] = useState('');
  const [actions, setActions] = useState([]);

  useEffect(() => {
    fetch('/api/v1/incidents').then(r => r.ok ? r.json() : Promise.reject(r.statusText))
      .then(data => setIncidents(data.content || []))
      .catch(e => setError(String(e)));
  }, []);

  const requestTicket = async incident => {
    const response = await fetch('/api/v1/actions/request', {
      method: 'POST',
      headers: {'Content-Type':'application/json'},
      body: JSON.stringify({
        incidentId: incident.id,
        actionType: 'CREATE_TICKET',
        payload: JSON.stringify({
          title: `opsPilot incident ${incident.id}: ${incident.exceptionType}`,
          description: incident.messagePattern || ''
        }),
        requestedBy: 'dashboard'
      })
    });
    const action = await response.json();
    setActions(current => [action, ...current]);
  };

  const decideAction = async (actionId, decision) => {
    await fetch(`/api/v1/actions/${actionId}/${decision}`, {method:'POST'});
    setActions(current => current.map(action =>
      action.id === actionId ? {...action, status: decision === 'approve' ? 'APPROVED' : 'REJECTED'} : action));
  };

  return <main>
    <h1>opsPilot</h1>
    <p>Incident investigation and human-approved actions</p>
    {error && <div className="error">{error}</div>}
    <section className="grid">{incidents.map(i =>
      <article key={i.id}>
        <h2>{i.exceptionType}</h2>
        <div><b>{i.service}</b> · {i.status}</div>
        <p>{i.messagePattern || 'No message'}</p>
        <div className="actions">
          <button onClick={async () => {
            await fetch(`/api/v1/incidents/${i.id}/acknowledge`, {method:'POST'});
            location.reload();
          }}>Acknowledge</button>
          <button onClick={() => requestTicket(i)}>Request ticket</button>
        </div>
      </article>
    )}</section>
    {actions.length > 0 && <section>
      <h2>Pending approvals</h2>
      {actions.map(action => <article className="action" key={action.id}>
        <b>Action #{action.id}</b> · {action.status}
        {action.status === 'PENDING_APPROVAL' && <div className="actions">
          <button onClick={() => decideAction(action.id, 'approve')}>Approve</button>
          <button className="reject" onClick={() => decideAction(action.id, 'reject')}>Reject</button>
        </div>}
      </article>)}
    </section>}
  </main>;
}

createRoot(document.getElementById('root')).render(<App />);
