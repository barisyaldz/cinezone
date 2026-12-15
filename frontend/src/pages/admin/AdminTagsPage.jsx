import { useEffect, useState } from 'react'
import { FiAward, FiPlus, FiEdit2, FiTrash2 } from 'react-icons/fi'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import TagBadge from '../../components/common/TagBadge'
import TagFormFields, { EMPTY_TAG } from '../../components/admin/TagFormFields'
import { getTags, createTag, updateTag, deleteTag } from '../../api/tagsApi'
import { apiErrorMessage } from '../../api/supportApi'

/** Unvanları oluşturma/düzenleme. Kullanıcıya atama, kullanıcı detay sayfasından yapılır. */
export default function AdminTagsPage() {
  const [tags, setTags] = useState(null)
  const [editing, setEditing] = useState(null) // null | 'new' | tag
  const [form, setForm] = useState(EMPTY_TAG)
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const [toDelete, setToDelete] = useState(null)

  const load = () => getTags().then(r => setTags(r.data)).catch(() => setTags([]))
  useEffect(() => { load() }, [])

  const openNew = () => { setForm(EMPTY_TAG); setError(''); setEditing('new') }
  const openEdit = (t) => {
    setForm({ name: t.name, description: t.description || '', icon: t.icon || '', imageUrl: t.imageUrl || '', color: t.color })
    setError(''); setEditing(t)
  }

  const save = async (e) => {
    e.preventDefault()
    if (form.name.trim().length < 2) return setError('Unvan adı en az 2 karakter olmalıdır.')
    setSaving(true); setError('')
    try {
      if (editing === 'new') await createTag(form)
      else await updateTag(editing.id, form)
      setEditing(null)
      load()
    } catch (err) {
      setError(apiErrorMessage(err, 'Unvan kaydedilemedi.'))
    } finally {
      setSaving(false)
    }
  }

  const confirmDelete = async () => {
    const t = toDelete
    setToDelete(null)
    try { await deleteTag(t.id); load() } catch (err) { alertError(err) }
  }
  const alertError = (err) => setError(apiErrorMessage(err))

  if (!tags) return <AppSpinner text="Unvanlar yükleniyor…" />

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem', gap: '.75rem', flexWrap: 'wrap' }}>
        <div>
          <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem' }}><FiAward /> Unvanlar</h1>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.86rem', marginTop: '.25rem' }}>
            Unvanlar kullanıcıların profilinde görünür. Görev ödülü olan unvanlar görevi tamamlayana otomatik verilir; elle atamak için Kullanıcılar → kullanıcı detayı → Unvanlar bölümünü kullanın.
          </p>
        </div>
        <button className="btn-primary-ct" onClick={openNew}><FiPlus /> Yeni Unvan</button>
      </div>

      {error && !editing && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="ct-card" style={{ padding: 0 }}>
        {tags.length === 0 ? (
          <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem' }}>Henüz unvan yok. "Yeni Unvan" ile ilkini oluşturun.</p>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead><tr><th>Unvan</th><th>Açıklama</th><th>Kullanıcı</th><th></th></tr></thead>
              <tbody>
                {tags.map(t => (
                  <tr key={t.id}>
                    <td><TagBadge tag={t} /></td>
                    <td style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', maxWidth: 360 }}>{t.description || '—'}</td>
                    <td>{t.userCount}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '.4rem', justifyContent: 'flex-end' }}>
                        <button className="btn-outline-ct" style={{ fontSize: '.78rem', padding: '.3rem .6rem' }} onClick={() => openEdit(t)}><FiEdit2 size={12} /> Düzenle</button>
                        <button className="btn-danger-ct" style={{ fontSize: '.78rem', padding: '.3rem .6rem' }} onClick={() => setToDelete(t)}><FiTrash2 size={12} /> Sil</button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <AppModal open={!!editing} onClose={() => setEditing(null)} title={editing === 'new' ? 'Yeni Unvan' : 'Unvanı Düzenle'} maxWidth={560}>
        <form onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {error && <div className="ct-alert ct-alert-error" style={{ fontSize: '.86rem' }}>{error}</div>}
          <TagFormFields form={form} onChange={setForm} onError={setError} autoFocus />
          <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
            <button type="button" className="btn-ghost-ct" onClick={() => setEditing(null)}>İptal</button>
            <button type="submit" className="btn-primary-ct" disabled={saving}>{saving ? 'Kaydediliyor…' : 'Kaydet'}</button>
          </div>
        </form>
      </AppModal>

      <ConfirmDialog
        open={!!toDelete}
        title="Unvanı Sil"
        message={toDelete ? `"${toDelete.name}" unvanı silinecek ve ${toDelete.userCount} kullanıcının profilinden kaldırılacak.` : ''}
        confirmLabel="Sil"
        danger
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      />
    </div>
  )
}
