import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { FiSearch, FiX } from 'react-icons/fi'
import * as adminApi from '../../api/adminApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import AppPagination from '../../components/common/AppPagination'
import UserAvatar from '../../components/common/UserAvatar'
import { useDebounce } from '../../hooks/useDebounce'
import { formatDateTime } from '../../utils/restrictions'
import RevokeSanctionModal from '../../components/admin/RevokeSanctionModal'

const FILTERS = [
  { value: 'bans', label: 'Banlılar', hint: 'Aktif hesap ve IP banları' },
  { value: 'active', label: 'Tüm aktif kısıtlamalar', hint: 'Ban, timeout, yorum ve mesaj yasakları' },
  { value: 'all', label: 'Tüm geçmiş', hint: 'Uyarılar ve kaldırılmış yaptırımlar dahil' },
]

const BAN_TYPES = ['BAN', 'IP_BAN']

/**
 * Admin: kimin, neden, kim tarafından, ne zamana kadar yasaklandığı. Kayıtlar silinmez;
 * "Kaldır" yaptırımı sona erdirir ve geçmişte "Kaldırıldı" olarak kalır.
 */
export default function AdminSanctionsPage() {
  const navigate = useNavigate()
  const [filter, setFilter] = useState('bans')
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [revoking, setRevoking] = useState(null)   // SanctionListItem
  const [msg, setMsg] = useState(null)
  const debouncedQuery = useDebounce(query)

  const load = () => {
    setData(null)
    adminApi.listSanctions({ filter, q: debouncedQuery, page })
      .then(r => setData(r.data))
      .catch(e => { setData({ content: [], totalPages: 0, totalElements: 0 }); setMsg({ text: e.response?.data?.message || 'Liste yüklenemedi', error: true }) })
  }
  useEffect(() => { load() }, [filter, debouncedQuery, page])
  useEffect(() => { setPage(0) }, [filter, debouncedQuery])

  const current = FILTERS.find(f => f.value === filter)

  return (
    <div>
      <RevokeSanctionModal sanction={revoking?.sanction} displayName={revoking?.displayName}
        onClose={() => setRevoking(null)}
        onDone={(text) => { setMsg({ text: `${revoking.displayName}: ${text}` }); load() }} />

      <div className="page-header">
        <h1>🔨 Yaptırımlar</h1>
        <p>{data ? `${data.totalElements} kayıt · ${current.hint}` : current.hint}</p>
      </div>

      {msg && <div className={`ct-alert ${msg.error ? 'ct-alert-error' : 'ct-alert-success'}`} style={{ marginBottom: '1rem' }}>{msg.text}</div>}

      <div className="ct-card" style={{ padding: '1.5rem' }}>
        <div style={{ display: 'flex', gap: '.75rem', flexWrap: 'wrap', marginBottom: '1.25rem', alignItems: 'center' }}>
          <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap' }}>
            {FILTERS.map(f => (
              <button key={f.value} className={filter === f.value ? 'btn-primary-ct' : 'btn-ghost-ct'}
                style={{ fontSize: '.85rem' }} onClick={() => setFilter(f.value)} title={f.hint}>
                {f.label}
              </button>
            ))}
          </div>
          <div className="search-bar" style={{ maxWidth: 320, flex: 1, minWidth: 200 }}>
            <FiSearch className="search-bar-icon" />
            <input className="ct-input" placeholder="Kullanıcı adı veya e-posta…" value={query}
              onChange={e => setQuery(e.target.value)} style={{ paddingLeft: '2.5rem' }} />
          </div>
        </div>

        {!data ? <AppSpinner /> : data.content.length === 0 ? (
          <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem 0' }}>
            {filter === 'bans' ? 'Şu an banlı kullanıcı yok.' : 'Kayıt bulunamadı.'}
          </p>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead>
                <tr>
                  <th>Kullanıcı</th><th>Tür</th><th>Sebep</th><th>Uygulayan</th><th>Tarih</th><th>Bitiş</th><th></th>
                </tr>
              </thead>
              <tbody>
                {data.content.map(row => {
                  const s = row.sanction
                  return (
                    <tr key={s.id}>
                      <td>
                        <div onClick={() => navigate(`/admin/users/${row.userId}`)}
                          style={{ display: 'flex', alignItems: 'center', gap: '.6rem', cursor: 'pointer' }}>
                          <UserAvatar avatarUrl={row.avatarUrl} displayName={row.displayName} size={30} fontSize={12} />
                          <div style={{ minWidth: 0 }}>
                            <div style={{ fontWeight: 700, color: 'var(--ct-secondary)' }}>{row.displayName}</div>
                            <div style={{ fontSize: '.76rem', color: 'var(--ct-text-muted)' }}>{row.email}</div>
                          </div>
                        </div>
                      </td>
                      <td>
                        <AppBadge variant={BAN_TYPES.includes(s.type) ? 'red' : s.type === 'WARNING' ? 'gray' : 'yellow'}>{s.typeLabel}</AppBadge>
                        {s.revokedAt && <div style={{ marginTop: '.3rem' }}><AppBadge variant="gray">Kaldırıldı</AppBadge></div>}
                        {s.ips?.length > 0 && (
                          <div style={{ fontSize: '.74rem', color: 'var(--ct-text-muted)', marginTop: '.3rem', overflowWrap: 'anywhere' }}>
                            IP: {s.ips.join(', ')}
                          </div>
                        )}
                      </td>
                      <td style={{ maxWidth: 280, overflowWrap: 'anywhere', color: s.reason ? 'var(--ct-text)' : 'var(--ct-text-dim)', fontSize: '.86rem' }}>
                        {s.reason || 'Sebep yazılmamış'}
                        {s.userMessage && (
                          <div style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.3rem', fontStyle: 'italic' }}>
                            Kullanıcıya mesaj: {s.userMessage}
                          </div>
                        )}
                      </td>
                      <td style={{ fontSize: '.85rem' }}>
                        {s.createdByName || 'Yönetici'}
                        {s.revokedAt && (
                          <div style={{ fontSize: '.74rem', color: 'var(--ct-text-muted)' }}>
                            Kaldıran: {s.revokedByName || 'bir yönetici'} · {formatDateTime(s.revokedAt)}
                            {s.revokeMessage && <div style={{ fontStyle: 'italic' }}>Mesaj: {s.revokeMessage}</div>}
                          </div>
                        )}
                      </td>
                      <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)', whiteSpace: 'nowrap' }}>{formatDateTime(s.createdAt)}</td>
                      <td style={{ fontSize: '.82rem', whiteSpace: 'nowrap' }}>
                        {s.type === 'WARNING' ? '—' : s.expiresAt ? formatDateTime(s.expiresAt) : <strong style={{ color: 'var(--ct-danger)' }}>Süresiz</strong>}
                      </td>
                      <td>
                        {row.canRevoke && (
                          <button className="btn-ghost-ct" onClick={() => setRevoking(row)} style={{ fontSize: '.8rem', padding: '.25rem .6rem' }}>
                            <FiX size={13} /> Kaldır
                          </button>
                        )}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        <AppPagination page={page} totalPages={data?.totalPages} onChange={setPage} />
      </div>
    </div>
  )
}
