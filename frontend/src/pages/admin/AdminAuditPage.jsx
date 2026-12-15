import { useEffect, useState } from 'react'
import { FiSearch, FiX } from 'react-icons/fi'
import { getAudit, getAuditFilters } from '../../api/adminApi'
import AuditList from '../../components/admin/AuditList'
import AppPagination from '../../components/common/AppPagination'
import AppSpinner from '../../components/common/AppSpinner'
import { useDebounce } from '../../hooks/useDebounce'

const EMPTY = { group: '', actorId: '', q: '', from: '', to: '' }

export default function AdminAuditPage() {
  const [filters, setFilters] = useState(EMPTY)
  const [options, setOptions] = useState({ groups: [], actors: [] })
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const q = useDebounce(filters.q)
  const { group, actorId, from, to } = filters

  useEffect(() => { getAuditFilters().then(r => setOptions(r.data)).catch(() => {}) }, [])

  useEffect(() => {
    let stale = false
    setError('')
    getAudit({ group, actorId, q, from, to, page })
      .then(r => { if (!stale) setData(r.data) })
      .catch(e => { if (!stale) setError(e.response?.data?.message || 'İşlem geçmişi yüklenemedi.') })
    return () => { stale = true }
  }, [group, actorId, q, from, to, page])

  const set = (key) => (e) => { setFilters(f => ({ ...f, [key]: e.target.value })); setPage(0) }
  const active = Object.values(filters).some(Boolean)

  return (
    <div>
      <div className="page-header">
        <h1>İşlem Geçmişi</h1>
        <p>Yöneticilerin yaptığı her ekleme, silme, düzenleme, yasaklama ve giriş. Kayıtlar silinemez ve değiştirilemez.</p>
      </div>

      <div className="ct-card" style={{ padding: '1.25rem', marginBottom: '1rem', display: 'flex', gap: '.75rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        <div style={{ flex: '2 1 220px' }}>
          <label className="ct-label" htmlFor="audit-q">Ara</label>
          <div className="search-bar">
            <FiSearch className="search-bar-icon" />
            <input id="audit-q" className="ct-input" placeholder="Yönetici, film, kullanıcı, sebep…" value={filters.q} onChange={set('q')} />
          </div>
        </div>
        <Select id="audit-group" label="İşlem türü" value={group} onChange={set('group')} options={options.groups} />
        <Select id="audit-actor" label="Yönetici" value={actorId} onChange={set('actorId')} options={options.actors} />
        <div>
          <label className="ct-label" htmlFor="audit-from">Başlangıç</label>
          <input id="audit-from" type="date" className="ct-input" value={from} max={to || undefined} onChange={set('from')} />
        </div>
        <div>
          <label className="ct-label" htmlFor="audit-to">Bitiş</label>
          <input id="audit-to" type="date" className="ct-input" value={to} min={from || undefined} onChange={set('to')} />
        </div>
        {active && <button className="btn-ghost-ct" onClick={() => { setFilters(EMPTY); setPage(0) }}><FiX /> Temizle</button>}
      </div>

      {error && <div className="ct-alert ct-alert-error">{error}</div>}
      {!error && !data && <AppSpinner />}
      {!error && data && (
        <div className="ct-card" style={{ padding: '1.25rem 1.5rem' }}>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', marginBottom: '.75rem' }}>{data.totalElements} kayıt</p>
          {data.content.length === 0
            ? <p style={{ textAlign: 'center', color: 'var(--ct-text-muted)', padding: '2rem 0' }}>{active ? 'Bu süzgeçlere uyan işlem yok.' : 'Henüz kayıtlı işlem yok.'}</p>
            : <AuditList entries={data.content} />}
          <AppPagination page={page} totalPages={data.totalPages} onChange={setPage} />
        </div>
      )}
    </div>
  )
}

function Select({ id, label, value, onChange, options }) {
  return (
    <div style={{ flex: '1 1 150px' }}>
      <label className="ct-label" htmlFor={id}>{label}</label>
      <select id={id} className="ct-input" value={value} onChange={onChange}>
        <option value="">Tümü</option>
        {options.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}
      </select>
    </div>
  )
}
