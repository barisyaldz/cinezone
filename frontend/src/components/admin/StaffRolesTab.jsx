import { useEffect, useState } from 'react'
import { FiPlus, FiEdit2, FiTrash2, FiSave } from 'react-icons/fi'
import AppSpinner from '../common/AppSpinner'
import ConfirmDialog from '../common/ConfirmDialog'
import AppModal from '../common/AppModal'
import EmojiPicker from '../common/EmojiPicker'
import {
  getSupportCategories, getStaffRoles, createStaffRole, updateStaffRole, deleteStaffRole,
  getSupportStaff, setStaffRoles, apiErrorMessage,
} from '../../api/supportApi'

const EMPTY_ROLE = { name: '', color: '#3b82f6', emoji: '', categories: [] }

/** Discord rolü gibi renkli unvan rozeti. */
export function StaffRoleChip({ role, active = true, onClick }) {
  return (
    <span
      onClick={onClick}
      style={{
        display: 'inline-flex', alignItems: 'center', gap: '.3rem',
        padding: '.2rem .6rem', borderRadius: 999, fontSize: '.78rem', fontWeight: 700,
        border: `1px solid ${active ? role.color : 'var(--ct-border)'}`,
        background: active ? `${role.color}22` : 'transparent',
        color: active ? role.color : 'var(--ct-text-dim)',
        cursor: onClick ? 'pointer' : 'default', userSelect: 'none', whiteSpace: 'nowrap',
      }}
    >
      <span style={{ width: 8, height: 8, borderRadius: '50%', background: active ? role.color : 'var(--ct-text-dim)' }} />
      {role.emoji && <span>{role.emoji}</span>}
      {role.name}
    </span>
  )
}

/**
 * Site yöneticisi: ekip unvanları (Moderasyon Ekibi, Ödeme Ekibi...) ve kimin hangi unvanı taşıdığı.
 * Yeni destek talebi yalnızca o kategoriye bakan unvanı taşıyanlara bildirilir.
 */
export default function StaffRolesTab() {
  const [categories, setCategories] = useState([])
  const [roles, setRoles] = useState(null)
  const [staff, setStaff] = useState([])
  const [draft, setDraft] = useState({})
  const [saving, setSaving] = useState(null)
  const [editing, setEditing] = useState(null)   // null | { id?, ...EMPTY_ROLE }
  const [msg, setMsg] = useState({ text: '', type: 'success' })

  const flash = (text, type = 'success') => setMsg({ text, type })

  const load = () => {
    getStaffRoles().then(r => setRoles(r.data)).catch(err => { setRoles([]); flash(apiErrorMessage(err), 'error') })
    getSupportStaff().then(r => {
      setStaff(r.data)
      setDraft(Object.fromEntries(r.data.map(s => [s.userId, s.roleIds])))
    }).catch(() => {})
  }

  useEffect(() => {
    getSupportCategories().then(r => setCategories(r.data)).catch(() => {})
    load()
  }, [])

  const categoryLabel = (code) => categories.find(c => c.code === code)?.label || code

  const toggle = (userId, roleId) => setDraft(d => {
    const cur = d[userId] || []
    return { ...d, [userId]: cur.includes(roleId) ? cur.filter(id => id !== roleId) : [...cur, roleId] }
  })

  const saveMember = async (s) => {
    setSaving(s.userId); flash('')
    try {
      const { data } = await setStaffRoles(s.userId, draft[s.userId] || [])
      setStaff(list => list.map(x => x.userId === s.userId ? data : x))
      flash(`${data.displayName} için unvanlar kaydedildi.`)
      getStaffRoles().then(r => setRoles(r.data)).catch(() => {})
    } catch (err) {
      flash(apiErrorMessage(err), 'error')
    } finally {
      setSaving(null)
    }
  }

  const saveRole = async () => {
    const body = { name: editing.name.trim(), color: editing.color, emoji: editing.emoji || null, categories: editing.categories }
    try {
      if (editing.id) await updateStaffRole(editing.id, body)
      else await createStaffRole(body)
      flash(`"${body.name}" kaydedildi.`)
      setEditing(null)
      load()
    } catch (err) {
      flash(apiErrorMessage(err), 'error')
    }
  }

  const [removing, setRemoving] = useState(null)
  const removeRole = async (role) => {
    setRemoving(null)
    try {
      await deleteStaffRole(role.id)
      flash(`"${role.name}" silindi.`)
      load()
    } catch (err) {
      flash(apiErrorMessage(err), 'error')
    }
  }

  if (!roles) return <AppSpinner text="Ekip yükleniyor…" />

  const uncovered = categories.filter(c => !roles.some(r => r.categories.includes(c.code) && r.memberCount > 0))
  const editInvalid = editing && (editing.name.trim().length < 2 || editing.categories.length === 0)

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <ConfirmDialog open={!!removing} title="Ekip Unvanını Sil" danger confirmLabel="Sil"
        message={removing && `"${removing.name}" unvanı silinsin mi? Taşıyan ${removing.memberCount} kişiden de kaldırılır.`}
        onCancel={() => setRemoving(null)} onConfirm={() => removeRole(removing)} />
      {msg.text && <div className={`ct-alert ct-alert-${msg.type === 'error' ? 'error' : 'success'}`} style={{ fontSize: '.86rem' }}>{msg.text}</div>}

      <div className="ct-card" style={{ padding: '1.25rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '1rem', marginBottom: '.5rem', flexWrap: 'wrap' }}>
          <h3 className="ct-section-title" style={{ margin: 0 }}>Ekip Unvanları</h3>
          <button className="btn-primary-ct" style={{ fontSize: '.85rem' }} onClick={() => setEditing({ ...EMPTY_ROLE })}>
            <FiPlus size={14} /> Yeni Unvan
          </button>
        </div>
        <p style={{ color: 'var(--ct-text-muted)', fontSize: '.86rem', marginBottom: '1rem' }}>
          Yeni destek talebi yalnızca o kategoriye bakan unvanı taşıyan ekip üyelerine bildirilir; herkese gitmez.
          Bir kategoriye bakan kimse yoksa talep site yöneticilerine düşer. Site yöneticileri tüm talepleri görebilir.
        </p>
        {uncovered.length > 0 && (
          <div className="ct-alert ct-alert-info" style={{ fontSize: '.82rem', marginBottom: '1rem' }}>
            Kimsenin bakmadığı kategoriler (site yöneticilerine düşer): {uncovered.map(c => c.label).join(', ')}
          </div>
        )}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: '.75rem' }}>
          {roles.map(r => (
            <div key={r.id} style={{ border: '1px solid var(--ct-border)', borderLeft: `4px solid ${r.color}`, borderRadius: 'var(--ct-radius)', padding: '.85rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '.5rem' }}>
                <StaffRoleChip role={r} />
                <div style={{ display: 'flex', gap: '.25rem' }}>
                  <button className="btn-ghost-ct" style={{ padding: '.25rem .45rem' }} title="Düzenle"
                    onClick={() => setEditing({ id: r.id, name: r.name, color: r.color, emoji: r.emoji || '', categories: r.categories })}>
                    <FiEdit2 size={13} />
                  </button>
                  <button className="btn-ghost-ct" style={{ padding: '.25rem .45rem', color: 'var(--ct-danger)' }} title="Sil" onClick={() => setRemoving(r)}>
                    <FiTrash2 size={13} />
                  </button>
                </div>
              </div>
              <div style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)', marginTop: '.55rem' }}>
                {r.categories.map(categoryLabel).join(' · ')}
              </div>
              <div style={{ fontSize: '.75rem', color: 'var(--ct-text-dim)', marginTop: '.35rem' }}>{r.memberCount} kişi</div>
            </div>
          ))}
        </div>
      </div>

      <div className="ct-card" style={{ padding: '1.25rem' }}>
        <h3 className="ct-section-title" style={{ marginBottom: '.5rem' }}>Ekip Üyeleri</h3>
        <p style={{ color: 'var(--ct-text-muted)', fontSize: '.86rem', marginBottom: '1rem' }}>
          Unvana tıklayarak verin ya da alın, sonra Kaydet'e basın. Admin rolündeki bir kullanıcı hiçbir unvan taşımıyorsa destek talebi görmez.
        </p>
        {staff.length === 0 ? (
          <p style={{ color: 'var(--ct-text-muted)' }}>Henüz ekip üyesi yok. Kullanıcılar sayfasından admin atayabilirsiniz.</p>
        ) : staff.map(s => (
          <div key={s.userId} style={{ display: 'flex', alignItems: 'center', gap: '1rem', padding: '.75rem 0', borderTop: '1px solid var(--ct-border)', flexWrap: 'wrap' }}>
            <div style={{ minWidth: 180, flex: '0 0 auto' }}>
              <div style={{ fontWeight: 700 }}>{s.displayName}</div>
              <div style={{ fontSize: '.76rem', color: 'var(--ct-text-muted)' }}>
                {s.role === 'SUPERADMIN' ? 'Site yöneticisi' : 'Admin'} · {s.email}
              </div>
            </div>
            <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', flex: 1 }}>
              {roles.map(r => (
                <StaffRoleChip key={r.id} role={r} active={(draft[s.userId] || []).includes(r.id)} onClick={() => toggle(s.userId, r.id)} />
              ))}
            </div>
            <button className="btn-primary-ct" style={{ fontSize: '.8rem', padding: '.35rem .7rem' }} disabled={saving === s.userId} onClick={() => saveMember(s)}>
              <FiSave size={13} /> {saving === s.userId ? 'Kaydediliyor…' : 'Kaydet'}
            </button>
          </div>
        ))}
      </div>

      <AppModal open={!!editing} onClose={() => setEditing(null)} title={editing?.id ? 'Unvanı Düzenle' : 'Yeni Ekip Unvanı'} maxWidth={520}>
        {editing && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '.85rem' }}>
            <div style={{ textAlign: 'center' }}>
              <StaffRoleChip role={{ ...editing, name: editing.name || 'Önizleme' }} />
            </div>
            <div>
              <label className="ct-label">Ad</label>
              <input className="ct-input" maxLength={40} value={editing.name} placeholder="Örn. Moderasyon Ekibi"
                onChange={e => setEditing(x => ({ ...x, name: e.target.value }))} autoFocus />
            </div>
            <div style={{ display: 'flex', gap: '.75rem', alignItems: 'flex-end' }}>
              <div>
                <label className="ct-label">Renk</label>
                <input type="color" value={editing.color} onChange={e => setEditing(x => ({ ...x, color: e.target.value }))}
                  style={{ width: 56, height: 38, border: 'none', background: 'none', cursor: 'pointer' }} />
              </div>
              <div style={{ flex: 1 }}>
                <label className="ct-label">Emoji (isteğe bağlı)</label>
                <EmojiPicker value={editing.emoji} onChange={v => setEditing(x => ({ ...x, emoji: v }))} />
              </div>
            </div>
            <div>
              <label className="ct-label">Baktığı destek kategorileri</label>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(200px, 1fr))', gap: '.35rem' }}>
                {categories.map(c => (
                  <label key={c.code} title={c.description} style={{ display: 'flex', alignItems: 'center', gap: '.45rem', fontSize: '.86rem', cursor: 'pointer' }}>
                    <input type="checkbox" checked={editing.categories.includes(c.code)} style={{ width: 15, height: 15 }}
                      onChange={() => setEditing(x => ({
                        ...x,
                        categories: x.categories.includes(c.code) ? x.categories.filter(v => v !== c.code) : [...x.categories, c.code],
                      }))} />
                    {c.label}
                  </label>
                ))}
              </div>
            </div>
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
              <button className="btn-ghost-ct" onClick={() => setEditing(null)}>İptal</button>
              <button className="btn-primary-ct" disabled={editInvalid} onClick={saveRole}>Kaydet</button>
            </div>
          </div>
        )}
      </AppModal>
    </div>
  )
}
