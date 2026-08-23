import { useEffect, useState } from 'react';
import {
  Smartphone, Mail, RefreshCw, Plus, Trash2, Pencil, AlertTriangle,
  CheckCircle2, Copy, Check,
} from 'lucide-react';
import { AutoImportAPI, IngestionRulesAPI } from '../api/autoImport';
import { AutoImportStatus, IngestionRule, ProcessedMessageLog, ProcessStatus } from '../types';
import IngestionRuleFormModal from '../components/IngestionRuleFormModal';
import EmptyState from '../components/ui/EmptyState';

const STATUS_STYLE: Record<ProcessStatus, { cls: string; label: string }> = {
  CREATED: { cls: 'badge-success', label: 'Imported' },
  UPGRADED: { cls: 'badge-success', label: 'Upgraded by SMS' },
  DUPLICATE: { cls: 'badge-muted', label: 'Already recorded' },
  NO_RULE_MATCH: { cls: 'badge-muted', label: 'No rule matched' },
  NO_AMOUNT: { cls: 'badge-warning', label: 'No amount found' },
  NOT_A_TRANSACTION: { cls: 'badge-muted', label: 'Not a payment' },
  ERROR: { cls: 'badge-danger', label: 'Error' },
};

function formatDateTime(value: string | null) {
  if (!value) return 'Never';
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? 'Never' : d.toLocaleString('en-IN');
}

export default function AutoImport() {
  const [status, setStatus] = useState<AutoImportStatus | null>(null);
  const [rules, setRules] = useState<IngestionRule[]>([]);
  const [logEntries, setLogEntries] = useState<ProcessedMessageLog[]>([]);
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [syncMessage, setSyncMessage] = useState<string | null>(null);
  const [showAddRule, setShowAddRule] = useState(false);
  const [editRule, setEditRule] = useState<IngestionRule | null>(null);
  const [copied, setCopied] = useState(false);
  const [channelTab, setChannelTab] = useState<'SMS' | 'EMAIL'>('SMS');

  async function loadAll() {
    const [s, r, l] = await Promise.allSettled([
      AutoImportAPI.status(),
      IngestionRulesAPI.list(),
      AutoImportAPI.log(40),
    ]);
    if (s.status === 'fulfilled') setStatus(s.value);
    if (r.status === 'fulfilled') setRules(r.value);
    if (l.status === 'fulfilled') setLogEntries(l.value);
    setLoading(false);
  }

  useEffect(() => { loadAll(); }, []);

  async function handleEmailSync() {
    setSyncing(true);
    setSyncMessage(null);
    try {
      const res = await AutoImportAPI.runEmailSync();
      setSyncMessage(res.result);
    } catch (e: any) {
      setSyncMessage(e.message || 'Sync failed.');
    } finally {
      setSyncing(false);
      loadAll();
    }
  }

  async function handleDeleteRule(id: number) {
    if (!window.confirm('Remove this import rule?')) return;
    try {
      await IngestionRulesAPI.remove(id);
      loadAll();
    } catch (e: any) {
      setSyncMessage(e.message || 'Could not delete the rule.');
    }
  }

  function copyEndpoint() {
    const url = `${window.location.protocol}//${window.location.hostname}:8080/api/ingest/sms`;
    navigator.clipboard?.writeText(url).then(
      () => { setCopied(true); setTimeout(() => setCopied(false), 2000); },
      () => setSyncMessage('Could not copy — the URL is ' + url),
    );
  }

  const visibleRules = rules.filter((r) => r.channel === channelTab);

  if (loading) {
    return <div className="flex-gap-8"><div className="spinner" /> Loading auto-import…</div>;
  }

  return (
    <div>
      {/* ---------- Channel status ---------- */}
      <div className="grid grid-2" style={{ marginBottom: 22 }}>
        <div className="card">
          <div className="flex-gap-12" style={{ marginBottom: 14 }}>
            <div className="icon-badge" style={{ background: 'var(--success-bg)', width: 44, height: 44 }}>
              <Smartphone size={20} color="var(--success)" />
            </div>
            <div>
              <div className="flex-gap-8">
                <span style={{ fontWeight: 800, fontSize: 15 }}>SMS</span>
                <span className="badge badge-success">Primary</span>
              </div>
              <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>
                Every bank texts you — this catches the most.
              </div>
            </div>
          </div>
          {status?.smsConfigured ? (
            <>
              <span className="badge badge-success"><CheckCircle2 size={12} /> Endpoint active</span>
              <div className="muted" style={{ fontSize: 13, marginTop: 12 }}>
                {status.smsRuleCount} rule(s) · last message {formatDateTime(status.lastSmsReceivedAt)}
              </div>
            </>
          ) : (
            <>
              <span className="badge badge-warning"><AlertTriangle size={12} /> Not configured</span>
              <div className="muted" style={{ fontSize: 13, marginTop: 12, lineHeight: 1.6 }}>
                Set <code>INGEST_TOKEN</code> when starting the backend, then point an SMS
                forwarding app on your phone at the endpoint below. Setup steps are in the README.
              </div>
            </>
          )}
          <div className="flex-gap-8" style={{ marginTop: 14 }}>
            <button className="btn btn-outline btn-sm" onClick={copyEndpoint}>
              {copied ? <><Check size={14} /> Copied</> : <><Copy size={14} /> Copy endpoint URL</>}
            </button>
          </div>
        </div>

        <div className="card">
          <div className="flex-gap-12" style={{ marginBottom: 14 }}>
            <div className="icon-badge" style={{ background: 'var(--primary-light)', width: 44, height: 44 }}>
              <Mail size={20} color="var(--primary)" />
            </div>
            <div>
              <div className="flex-gap-8">
                <span style={{ fontWeight: 800, fontSize: 15 }}>Email</span>
                <span className="badge badge-muted">Backup</span>
              </div>
              <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>
                {status?.emailConfigured ? status.emailAddress : 'Only some banks email every payment.'}
              </div>
            </div>
          </div>
          {status?.emailConfigured ? (
            <>
              {status.emailLastError
                ? <span className="badge badge-danger"><AlertTriangle size={12} /> {status.emailLastError}</span>
                : <span className="badge badge-success"><CheckCircle2 size={12} /> Connected</span>}
              <div className="muted" style={{ fontSize: 13, marginTop: 12 }}>
                Checks every {status.emailPollIntervalMinutes} min · last run {formatDateTime(status.emailLastSyncAt)}
                <br />{status.emailLastSyncResult}
              </div>
            </>
          ) : (
            <>
              <span className="badge badge-muted">Not configured</span>
              <div className="muted" style={{ fontSize: 13, marginTop: 12, lineHeight: 1.6 }}>
                Optional. Set <code>EMAIL_ADDRESS</code> and <code>EMAIL_APP_PASSWORD</code> to
                also pick up transactions your bank only emails.
              </div>
            </>
          )}
          <button className="btn btn-outline btn-sm" style={{ marginTop: 14 }}
                  onClick={handleEmailSync} disabled={syncing || !status?.emailConfigured}>
            <RefreshCw size={14} className={syncing ? 'spin-icon' : ''} /> {syncing ? 'Syncing…' : 'Sync email now'}
          </button>
        </div>
      </div>

      {syncMessage && <div className="badge badge-muted" style={{ marginBottom: 18 }}>{syncMessage}</div>}

      <div className="card-flat" style={{ marginBottom: 22, borderLeft: '3px solid var(--success)' }}>
        <div style={{ fontSize: 13.5, lineHeight: 1.7 }}>
          <strong>How duplicates are avoided.</strong> If a payment arrives on both channels, SMS wins:
          the email-created entry is replaced in place rather than counted twice. Anything you typed
          in yourself is never overwritten. Matching uses amount + direction within a 3-day window.
        </div>
      </div>

      {/* ---------- Rules ---------- */}
      <div className="card" style={{ marginBottom: 22 }}>
        <div className="section-head">
          <div>
            <div className="section-title">Import Rules</div>
            <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>
              One per bank per channel. If something isn't importing, check the log below and adjust the pattern.
            </div>
          </div>
          <div className="flex-gap-8">
            <div className="segmented">
              <button className={channelTab === 'SMS' ? 'active' : ''} onClick={() => setChannelTab('SMS')}>SMS</button>
              <button className={channelTab === 'EMAIL' ? 'active' : ''} onClick={() => setChannelTab('EMAIL')}>Email</button>
            </div>
            <button className="btn btn-outline btn-sm" onClick={() => setShowAddRule(true)}><Plus size={14} /> Add</button>
          </div>
        </div>

        {visibleRules.length === 0 ? (
          <EmptyState title={`No ${channelTab === 'SMS' ? 'SMS' : 'email'} rules yet`}
                      subtitle="Add one per bank so their alerts get parsed automatically." />
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table className="table">
              <thead>
                <tr><th>Bank</th><th>Matches sender</th><th>Category</th><th>Status</th><th></th></tr>
              </thead>
              <tbody>
                {visibleRules.map((r) => (
                  <tr key={r.id}>
                    <td style={{ fontWeight: 600 }}>{r.name}</td>
                    <td><code style={{ fontSize: 12 }}>{r.senderMatch}</code></td>
                    <td>{r.defaultCategoryName || <span className="muted">Auto-predict</span>}</td>
                    <td>
                      {r.active
                        ? <span className="badge badge-success">Active</span>
                        : <span className="badge badge-muted">Off</span>}
                    </td>
                    <td>
                      <div className="flex-gap-8">
                        <button className="icon-btn" title="Edit" onClick={() => setEditRule(r)}><Pencil size={13} /></button>
                        <button className="icon-btn" title="Delete" onClick={() => handleDeleteRule(r.id)}><Trash2 size={13} /></button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* ---------- Activity ---------- */}
      <div className="card">
        <div className="section-title" style={{ marginBottom: 4 }}>Recent Activity</div>
        <div className="muted" style={{ fontSize: 12.5, marginBottom: 14 }}>
          Every message the importer looked at, and what it decided. Nothing here is ever
          deleted from your phone or mailbox.
        </div>
        {logEntries.length === 0 ? (
          <EmptyState title="Nothing processed yet"
                      subtitle="Once SMS forwarding or email sync is running, activity shows up here." />
        ) : (
          logEntries.map((entry) => {
            const style = STATUS_STYLE[entry.status] || { cls: 'badge-muted', label: entry.status };
            return (
              <div className="txn-row" key={entry.id}>
                <div className="txn-left">
                  <div className="icon-badge" style={{ background: '#F0F1F8', width: 32, height: 32, flexShrink: 0 }}>
                    {entry.channel === 'SMS'
                      ? <Smartphone size={14} color="var(--muted)" />
                      : <Mail size={14} color="var(--muted)" />}
                  </div>
                  <div style={{ minWidth: 0 }}>
                    <div className="txn-name text-clip">{entry.subject || entry.sender}</div>
                    <div className="txn-sub text-clip">
                      {entry.matchedRuleName ? `${entry.matchedRuleName} · ` : ''}{entry.detail}
                    </div>
                  </div>
                </div>
                <span className={'badge ' + style.cls}>{style.label}</span>
              </div>
            );
          })
        )}
      </div>

      {showAddRule && <IngestionRuleFormModal onClose={() => setShowAddRule(false)} onSaved={loadAll} />}
      {editRule && <IngestionRuleFormModal rule={editRule} onClose={() => setEditRule(null)} onSaved={loadAll} />}
    </div>
  );
}
