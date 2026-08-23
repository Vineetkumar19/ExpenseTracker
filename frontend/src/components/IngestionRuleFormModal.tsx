import { useState } from 'react';
import Modal from './ui/Modal';
import { IngestionRulesAPI } from '../api/autoImport';
import { useCategories } from '../hooks/useCategories';
import { IngestionChannel, IngestionRule } from '../types';

const DEFAULT_AMOUNT_REGEX = '(?:INR|Rs\\.?|RS\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)';

export default function IngestionRuleFormModal({
  onClose, onSaved, rule,
}: { onClose: () => void; onSaved?: () => void; rule?: IngestionRule }) {
  const isEdit = !!rule;
  const { categories } = useCategories();

  const [name, setName] = useState(rule?.name || '');
  const [channel, setChannel] = useState<IngestionChannel>(rule?.channel || 'SMS');
  const [senderMatch, setSenderMatch] = useState(rule?.senderMatch || '');
  const [amountRegex, setAmountRegex] = useState(rule?.amountRegex || DEFAULT_AMOUNT_REGEX);
  const [merchantRegex, setMerchantRegex] = useState(rule?.merchantRegex || '');
  const [debitKeywords, setDebitKeywords] = useState(rule?.debitKeywords || 'debited,spent,paid,purchase,withdrawn,sent');
  const [creditKeywords, setCreditKeywords] = useState(rule?.creditKeywords || 'credited,received,refund,cashback,deposited');
  const [ignoreKeywords, setIgnoreKeywords] = useState(rule?.ignoreKeywords || '');
  const [defaultCategoryId, setDefaultCategoryId] = useState<number | ''>(rule?.defaultCategoryId ?? '');
  const [active, setActive] = useState(rule?.active ?? true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function regexIsValid(pattern: string) {
    if (!pattern.trim()) return true;
    try {
      new RegExp(pattern);
      return true;
    } catch {
      return false;
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!name.trim() || !senderMatch.trim() || !amountRegex.trim()) {
      setError('Label, sender match and amount pattern are all required.');
      return;
    }
    if (!regexIsValid(amountRegex)) {
      setError('The amount pattern is not a valid regular expression.');
      return;
    }
    if (!regexIsValid(merchantRegex)) {
      setError('The merchant pattern is not a valid regular expression.');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const payload = {
        name: name.trim(),
        channel,
        senderMatch: senderMatch.trim(),
        amountRegex: amountRegex.trim(),
        merchantRegex: merchantRegex.trim() || undefined,
        debitKeywords,
        creditKeywords,
        ignoreKeywords: ignoreKeywords.trim() || undefined,
        defaultCategoryId: defaultCategoryId === '' ? null : Number(defaultCategoryId),
        active,
      };
      if (isEdit && rule) await IngestionRulesAPI.update(rule.id, payload);
      else await IngestionRulesAPI.create(payload);
      onSaved?.();
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to save the rule.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal title={isEdit ? 'Edit Import Rule' : 'New Import Rule'} onClose={onClose} width={580}>
      <form onSubmit={handleSubmit}>
        <div className="segmented" style={{ marginBottom: 18 }}>
          <button type="button" className={channel === 'SMS' ? 'active' : ''} onClick={() => setChannel('SMS')}>SMS</button>
          <button type="button" className={channel === 'EMAIL' ? 'active' : ''} onClick={() => setChannel('EMAIL')}>Email</button>
        </div>

        <div className="input-row">
          <div className="field">
            <label>Bank / label</label>
            <input className="input" placeholder="e.g. SBI" value={name} onChange={(e) => setName(e.target.value)} autoFocus />
          </div>
          <div className="field">
            <label>{channel === 'SMS' ? 'Sender IDs contain' : 'From address contains'}</label>
            <input className="input" placeholder={channel === 'SMS' ? 'SBIUPI,SBIINB' : 'sbi.co.in'}
                   value={senderMatch} onChange={(e) => setSenderMatch(e.target.value)} />
          </div>
        </div>
        <div className="muted" style={{ fontSize: 12, marginTop: -8, marginBottom: 16 }}>
          Comma-separated; any one match is enough. Operator prefixes like <code>AD-</code> change constantly, so match the stable middle part only.
        </div>

        <div className="field">
          <label>Amount pattern (regex — needs exactly one capture group)</label>
          <input className="input mono" value={amountRegex} onChange={(e) => setAmountRegex(e.target.value)} />
        </div>

        <div className="field">
          <label>Merchant pattern (regex, optional)</label>
          <input className="input mono" placeholder="Falls back to the email subject / bank name"
                 value={merchantRegex} onChange={(e) => setMerchantRegex(e.target.value)} />
        </div>

        <div className="input-row">
          <div className="field">
            <label>Money-out keywords</label>
            <input className="input" value={debitKeywords} onChange={(e) => setDebitKeywords(e.target.value)} />
          </div>
          <div className="field">
            <label>Money-in keywords</label>
            <input className="input" value={creditKeywords} onChange={(e) => setCreditKeywords(e.target.value)} />
          </div>
        </div>

        <div className="field">
          <label>Ignore keywords (never import if present)</label>
          <input className="input" placeholder="Leave blank to use the sensible defaults (OTP, offers, balance summaries…)"
                 value={ignoreKeywords} onChange={(e) => setIgnoreKeywords(e.target.value)} />
        </div>

        <div className="input-row">
          <div className="field">
            <label>Default category</label>
            <select className="select" value={defaultCategoryId} onChange={(e) => setDefaultCategoryId(e.target.value as any)}>
              <option value="">Auto-predict from merchant</option>
              {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          <div className="field">
            <label>Status</label>
            <select className="select" value={active ? '1' : '0'} onChange={(e) => setActive(e.target.value === '1')}>
              <option value="1">Active</option>
              <option value="0">Inactive</option>
            </select>
          </div>
        </div>

        {error && <div className="badge badge-danger" style={{ marginBottom: 12 }}>{error}</div>}
        <button type="submit" className="btn btn-primary btn-block" disabled={saving}>
          {saving ? 'Saving…' : isEdit ? 'Save Changes' : 'Add Rule'}
        </button>
      </form>
    </Modal>
  );
}
