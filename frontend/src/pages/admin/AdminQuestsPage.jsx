import { useEffect, useState } from 'react'
import { FiTarget, FiPlus, FiEdit2, FiTrash2, FiChevronDown, FiChevronUp, FiX } from 'react-icons/fi'
import AppSpinner from '../../components/common/AppSpinner'
import AppModal from '../../components/common/AppModal'
import AppBadge from '../../components/common/AppBadge'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import TagBadge from '../../components/common/TagBadge'
import TagFormFields, { EMPTY_TAG } from '../../components/admin/TagFormFields'
import { getAdminQuests, getQuestTypes, getQuestGenres, createQuest, updateQuest, setQuestActive, deleteQuest } from '../../api/questsApi'
import { getTags } from '../../api/tagsApi'
import { apiErrorMessage } from '../../api/supportApi'
import { goalSentence } from '../../utils/questGoal'

const MAX_LEVELS = 10
/** "4 seviyeli şablon" düğmesinin hedefleri, görev türüne göre. */
const LEVEL_TEMPLATES = {
  WATCH_HOURS: [10, 50, 100, 250],
  FILMS_WATCHED: [5, 25, 50, 100],
  MESSAGE_PARTNERS: [3, 10, 25, 50],
  // 10 saat ≈ 5 film (2 saatlik film) → izleme görevinin seviyeleriyle orantılı.
  COMMENT_COUNT: [5, 25, 50, 125],
  LIKE_COUNT: [5, 20, 40, 100],
  MESSAGE_POINTS: [20, 50, 100, 250],
  default: [5, 20, 50, 100],
}

let levelKey = 0
const newLevel = (target) => ({ key: ++levelKey, target, rewardMode: 'new', rewardTagId: '', newTag: EMPTY_TAG })
const EMPTY = { title: '', description: '', type: '', genre: '', levels: [newLevel(10)] }

function Step({ no, title, hint, children }) {
  return (
    <section>
      <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem', marginBottom: '.6rem', flexWrap: 'wrap' }}>
        <span style={{ width: 24, height: 24, borderRadius: '50%', background: 'var(--ct-primary)', color: '#fff', fontSize: '.78rem', fontWeight: 800, display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>{no}</span>
        <span style={{ fontWeight: 800 }}>{title}</span>
        {hint && <span style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)' }}>{hint}</span>}
      </div>
      {children}
    </section>
  )
}

const chip = (active) => ({
  padding: '.45rem .8rem', borderRadius: 10, cursor: 'pointer', fontSize: '.86rem', fontWeight: 600,
  border: `1px solid ${active ? 'var(--ct-primary)' : 'var(--ct-border)'}`,
  background: active ? 'var(--ct-primary-light)' : 'transparent',
  color: active ? 'var(--ct-text)' : 'var(--ct-text-muted)',
})

/** Seviyenin ödülü: formda yeni unvan, seçilen var olan unvan ya da hiçbiri. */
const rewardOf = (level, tags) =>
  level.rewardMode === 'new' ? (level.newTag.name.trim() ? level.newTag : null)
    : level.rewardMode === 'existing' ? tags.find(t => String(t.id) === String(level.rewardTagId))
      : null

/** Tek bir seviyenin kartı: kapalıyken özet, açıkken hedef + ödül unvanı düzenleme. */
function LevelCard({ level, index, unit, tags, open, onToggle, onChange, onRemove, onError }) {
  const set = (k, v) => onChange({ ...level, [k]: v })
  const reward = rewardOf(level, tags)
  return (
    <div style={{ border: `1px solid ${open ? 'var(--ct-primary)' : 'var(--ct-border)'}`, borderRadius: 12, overflow: 'hidden' }}>
      <div style={{ display: 'flex', alignItems: 'center', gap: '.6rem', padding: '.6rem .8rem', cursor: 'pointer', background: open ? 'var(--ct-primary-light)' : 'transparent' }} onClick={onToggle}>
        <span style={{ fontWeight: 800, fontSize: '.85rem', whiteSpace: 'nowrap' }}>Seviye {index + 1}</span>
        <span style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem', whiteSpace: 'nowrap' }}>{level.target || '?'} {unit}</span>
        <span style={{ color: 'var(--ct-text-dim)' }}>→</span>
        <span style={{ flex: 1, minWidth: 0 }}>
          {reward ? <TagBadge tag={reward} size="sm" /> : <span style={{ fontSize: '.8rem', color: 'var(--ct-text-dim)' }}>ödül yok</span>}
        </span>
        {onRemove && (
          <button type="button" className="btn-ghost-ct" title="Seviyeyi sil" style={{ padding: '.2rem .35rem' }}
            onClick={e => { e.stopPropagation(); onRemove() }}><FiX size={14} /></button>
        )}
        {open ? <FiChevronUp /> : <FiChevronDown />}
      </div>
      {open && (
        <div style={{ padding: '.9rem .9rem 1rem', display: 'flex', flexDirection: 'column', gap: '.9rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
            <label className="ct-label" style={{ margin: 0 }}>Hedef</label>
            <input className="ct-input" type="number" min={1} max={100000} value={level.target}
              onChange={e => set('target', e.target.value)} style={{ width: 110 }} />
            <span style={{ color: 'var(--ct-text-muted)' }}>{unit}</span>
          </div>
          <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap' }}>
            <button type="button" style={chip(level.rewardMode === 'new')} onClick={() => set('rewardMode', 'new')}>✨ Yeni unvan oluştur</button>
            <button type="button" style={chip(level.rewardMode === 'existing')} onClick={() => set('rewardMode', 'existing')} disabled={tags.length === 0}>Var olan unvanı ver</button>
            <button type="button" style={chip(level.rewardMode === 'none')} onClick={() => set('rewardMode', 'none')}>Ödülsüz</button>
          </div>
          {level.rewardMode === 'new' && (
            <TagFormFields form={level.newTag} onChange={t => set('newTag', t)} onError={onError} />
          )}
          {level.rewardMode === 'existing' && (
            <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap' }}>
              {tags.map(t => (
                <button key={t.id} type="button" onClick={() => set('rewardTagId', t.id)}
                  style={{ ...chip(String(level.rewardTagId) === String(t.id)), padding: '.35rem .5rem' }}>
                  <TagBadge tag={t} />
                </button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}

/**
 * Görev yönetimi. Admin adım adım ne yapılacağını (izle/yorum/beğen…), hangi film
 * türünde yapılacağını ve seviyeleri (her seviyenin hedefi + ödül unvanı) seçer.
 * Kullanıcı tek kart görür; bir seviyeyi bitirince sıradakine geçer, unvanı otomatik alır.
 */
export default function AdminQuestsPage() {
  const [quests, setQuests] = useState(null)
  const [types, setTypes] = useState([])
  const [genres, setGenres] = useState([])
  const [tags, setTags] = useState([])
  const [editing, setEditing] = useState(null)
  const [form, setForm] = useState(EMPTY)
  const [openLevel, setOpenLevel] = useState(0)
  const [error, setError] = useState('')
  const [msg, setMsg] = useState('')
  const [saving, setSaving] = useState(false)
  const [toDelete, setToDelete] = useState(null)

  const load = () => getAdminQuests().then(r => setQuests(r.data)).catch(() => setQuests([]))
  const loadTags = () => getTags().then(r => setTags(r.data)).catch(() => {})
  useEffect(() => {
    load()
    loadTags()
    getQuestTypes().then(r => setTypes(r.data)).catch(() => {})
    getQuestGenres().then(r => setGenres(r.data)).catch(() => {})
  }, [])

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))
  const setLevel = (i, level) => setForm(f => ({ ...f, levels: f.levels.map((l, j) => (j === i ? level : l)) }))
  const selectedType = types.find(t => t.code === form.type)
  const genreLabel = selectedType?.genreFilter ? (genres.find(g => g.value === form.genre)?.label || form.genre) : ''
  const firstSentence = goalSentence(form.type, form.levels[0]?.target, genreLabel)
  const firstReward = rewardOf(form.levels[0], tags)

  const addLevel = () => {
    const last = Number(form.levels[form.levels.length - 1]?.target) || 5
    set('levels', [...form.levels, newLevel(last * 2)])
    setOpenLevel(form.levels.length)
  }
  const removeLevel = (i) => {
    set('levels', form.levels.filter((_, j) => j !== i))
    setOpenLevel(0)
  }
  const applyTemplate = () => {
    const targets = LEVEL_TEMPLATES[form.type] || LEVEL_TEMPLATES.default
    set('levels', targets.map(newLevel))
    setOpenLevel(0)
  }

  const openNew = () => { setForm({ ...EMPTY, levels: [newLevel(10)] }); setOpenLevel(0); setError(''); setEditing('new') }
  const openEdit = (q) => {
    setForm({
      title: q.title, description: q.description || '', type: q.type, genre: q.genre || '',
      levels: q.levels.map(l => ({
        ...newLevel(l.target),
        rewardMode: l.rewardTag ? 'existing' : 'none',
        rewardTagId: l.rewardTag?.id || '',
      })),
    })
    setOpenLevel(-1); setError(''); setEditing(q)
  }

  const validate = () => {
    if (!form.type) return '1. adımda kullanıcının ne yapacağını seçin.'
    const names = new Set()
    for (let i = 0; i < form.levels.length; i++) {
      const l = form.levels[i]
      const target = Number(l.target)
      if (!(target >= 1)) return `${i + 1}. seviyenin hedefi en az 1 olmalıdır.`
      if (i > 0 && target <= Number(form.levels[i - 1].target)) return `${i + 1}. seviyenin hedefi bir önceki seviyeden büyük olmalıdır.`
      if (l.rewardMode === 'new') {
        const name = l.newTag.name.trim().toLocaleLowerCase('tr')
        if (name.length < 2) return `${i + 1}. seviyenin yeni unvan adı en az 2 karakter olmalıdır.`
        if (names.has(name)) return `${i + 1}. seviyenin unvan adı başka bir seviyeyle aynı.`
        names.add(name)
      }
      if (l.rewardMode === 'existing' && !l.rewardTagId) return `${i + 1}. seviye için verilecek unvanı seçin.`
    }
    return null
  }

  const save = async (e) => {
    e.preventDefault()
    const problem = validate()
    if (problem) return setError(problem)

    // Başlık boş bırakılırsa ilk seviyenin unvan adı, o da yoksa hedef cümlesi kullanılır.
    const title = form.title.trim() || (form.levels.length === 1 && firstReward?.name ? firstReward.name : firstSentence)
    if (title.length < 3) return setError('Görev başlığı en az 3 karakter olmalıdır.')

    setSaving(true); setError('')
    try {
      const payload = {
        title,
        description: form.description,
        type: form.type,
        genre: selectedType?.genreFilter ? form.genre : '',
        levels: form.levels.map(l => ({
          target: Number(l.target),
          rewardTagId: l.rewardMode === 'existing' ? Number(l.rewardTagId) : null,
          newTag: l.rewardMode === 'new' ? l.newTag : null,
        })),
      }
      if (editing === 'new') {
        await createQuest(payload)
        setMsg('Görev oluşturuldu, tüm kullanıcılara bildirim gönderildi. Hedefi zaten geçmiş olanlar unvanlarını hemen aldı.')
      } else {
        await updateQuest(editing.id, payload)
        setMsg('Görev güncellendi.')
      }
      setEditing(null)
      load()
      loadTags()
      setTimeout(() => setMsg(''), 5000)
    } catch (err) {
      setError(apiErrorMessage(err, 'Görev kaydedilemedi.'))
    } finally {
      setSaving(false)
    }
  }

  const toggleActive = async (q) => {
    try { await setQuestActive(q.id, !q.active); load() } catch (err) { setMsg(apiErrorMessage(err)) }
  }

  const confirmDelete = async () => {
    const q = toDelete
    setToDelete(null)
    try { await deleteQuest(q.id); load() } catch (err) { setMsg(apiErrorMessage(err)) }
  }

  if (!quests) return <AppSpinner text="Görevler yükleniyor…" />

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem', gap: '.75rem', flexWrap: 'wrap' }}>
        <div>
          <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem' }}><FiTarget /> Görevler</h1>
          <p style={{ color: 'var(--ct-text-muted)', fontSize: '.86rem', marginTop: '.25rem' }}>
            Aktif görevler tüm kullanıcıların Görevler sayfasında görünür. Bir görevin birden çok seviyesi olabilir; kullanıcı her seviyeyi bitirince o seviyenin unvanını otomatik kazanır ve sıradakine geçer.
          </p>
        </div>
        <button className="btn-primary-ct" onClick={openNew}><FiPlus /> Yeni Görev</button>
      </div>

      {msg && <div className="ct-alert ct-alert-success" style={{ marginBottom: '1rem' }}>{msg}</div>}

      <div className="ct-card" style={{ padding: 0 }}>
        {quests.length === 0 ? (
          <p style={{ color: 'var(--ct-text-muted)', textAlign: 'center', padding: '2rem' }}>Henüz görev yok. "Yeni Görev" ile ilkini oluşturun.</p>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead><tr><th>Görev</th><th>Seviyeler ve ödüller</th><th>Durum</th><th></th></tr></thead>
              <tbody>
                {quests.map(q => (
                  <tr key={q.id}>
                    <td>
                      <div style={{ fontWeight: 700 }}>{q.typeEmoji} {q.title}</div>
                      <div style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>
                        {q.typeLabel}{q.genreLabel ? ` · ${q.genreLabel}` : ''}{q.description ? ` · ${q.description}` : ''}
                      </div>
                    </td>
                    <td>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: '.25rem' }}>
                        {q.levels.map(l => (
                          <div key={l.levelNo} style={{ display: 'flex', alignItems: 'center', gap: '.4rem', fontSize: '.8rem', whiteSpace: 'nowrap' }}>
                            <span style={{ color: 'var(--ct-text-muted)', minWidth: 72 }}>{q.levels.length > 1 ? `${l.levelNo}. ` : ''}{l.target} {q.unit}</span>
                            {l.rewardTag ? <TagBadge tag={l.rewardTag} size="sm" /> : <span style={{ color: 'var(--ct-text-dim)' }}>—</span>}
                          </div>
                        ))}
                      </div>
                    </td>
                    <td>
                      <button className="btn-ghost-ct" style={{ padding: 0 }} onClick={() => toggleActive(q)} title="Aktif/pasif yap">
                        <AppBadge variant={q.active ? 'green' : 'gray'}>{q.active ? 'Aktif' : 'Pasif'}</AppBadge>
                      </button>
                    </td>
                    <td>
                      <div style={{ display: 'flex', gap: '.4rem', justifyContent: 'flex-end' }}>
                        <button className="btn-outline-ct" style={{ fontSize: '.78rem', padding: '.3rem .6rem' }} onClick={() => openEdit(q)}><FiEdit2 size={12} /> Düzenle</button>
                        <button className="btn-danger-ct" style={{ fontSize: '.78rem', padding: '.3rem .6rem' }} onClick={() => setToDelete(q)}><FiTrash2 size={12} /> Sil</button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <AppModal open={!!editing} onClose={() => setEditing(null)} title={editing === 'new' ? 'Yeni Görev' : 'Görevi Düzenle'} maxWidth={660}>
        <form onSubmit={save} style={{ display: 'flex', flexDirection: 'column', gap: '1.4rem' }}>
          {error && <div className="ct-alert ct-alert-error" style={{ fontSize: '.86rem' }}>{error}</div>}

          <Step no={1} title="Kullanıcı ne yapsın?">
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(170px, 1fr))', gap: '.5rem' }}>
              {types.map(t => (
                <button key={t.code} type="button" style={{ ...chip(form.type === t.code), textAlign: 'left' }} onClick={() => set('type', t.code)}>
                  <span style={{ fontSize: '1.1rem', marginRight: '.35rem' }}>{t.emoji}</span>{t.label}
                </button>
              ))}
            </div>
            {form.type === 'MESSAGE_PARTNERS' && (
              <p style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.5rem' }}>
                Yalnızca karşılıklı sohbetler sayılır: karşı taraf da cevap yazmış olmalı ve kullanıcıyı engellememiş olmalı. Rastgele kişilere spam atmak işe yaramaz.
              </p>
            )}
            {form.type === 'MESSAGE_POINTS' && (
              <p style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.5rem' }}>
                Karşılıklı sohbetlerde gönderilen her 100 mesaj 1 puan. Aynı kişiye 2 saniyede en fazla 1 mesaj atılabilir; cevap vermeyen birine atılan mesajlar sayılmaz.
              </p>
            )}
            {form.type === 'COMMENT_COUNT' && (
              <p style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.5rem' }}>
                Yalnız ana yorumlar sayılır (bir filme en fazla 2); yanıtlar ve anlamsız yorumlar ("aaaaa") sayılmaz. Yorum için filmin en az 20 dakikası izlenmiş olmalı.
              </p>
            )}
            {form.type === 'MUST_WATCH_COUNT' && (
              <p style={{ fontSize: '.78rem', color: 'var(--ct-text-muted)', marginTop: '.5rem' }}>
                Bir film bu listeye ancak %75'i gerçekten izlendikten sonra eklenebilir.
              </p>
            )}
          </Step>

          {selectedType?.genreFilter && (
            <Step no={2} title="Hangi film türünde?">
              <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap' }}>
                <button type="button" style={chip(!form.genre)} onClick={() => set('genre', '')}>Tüm filmler</button>
                {genres.map(g => (
                  <button key={g.value} type="button" style={chip(form.genre === g.value)} onClick={() => set('genre', g.value)}>{g.label}</button>
                ))}
              </div>
            </Step>
          )}

          {selectedType && (
            <Step no={selectedType.genreFilter ? 3 : 2} title="Seviyeler" hint="Her seviyenin hedefi bir öncekinden büyük olmalı">
              <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', marginBottom: '.7rem' }}>
                <button type="button" style={chip(false)} onClick={applyTemplate}>
                  🪜 4 seviyeli şablon ({(LEVEL_TEMPLATES[form.type] || LEVEL_TEMPLATES.default).join(' → ')} {selectedType.unit})
                </button>
                <button type="button" style={chip(false)} onClick={() => { set('levels', [form.levels[0]]); setOpenLevel(0) }} disabled={form.levels.length === 1}>
                  Tek seviye
                </button>
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '.5rem' }}>
                {form.levels.map((l, i) => (
                  <LevelCard
                    key={l.key}
                    level={l}
                    index={i}
                    unit={selectedType.unit}
                    tags={tags}
                    open={openLevel === i}
                    onToggle={() => setOpenLevel(openLevel === i ? -1 : i)}
                    onChange={lv => setLevel(i, lv)}
                    onRemove={form.levels.length > 1 ? () => removeLevel(i) : null}
                    onError={setError}
                  />
                ))}
              </div>
              {form.levels.length < MAX_LEVELS && (
                <button type="button" className="btn-outline-ct" style={{ marginTop: '.6rem', fontSize: '.84rem' }} onClick={addLevel}>
                  <FiPlus size={13} /> Seviye ekle
                </button>
              )}
            </Step>
          )}

          {selectedType && (
            <Step no={selectedType.genreFilter ? 4 : 3} title="Başlık ve açıklama" hint="isteğe bağlı">
              <div style={{ display: 'flex', flexDirection: 'column', gap: '.6rem' }}>
                <input className="ct-input" value={form.title} onChange={e => set('title', e.target.value)} maxLength={80}
                  placeholder={`örn. Sinema Yolculuğu (boş bırakılırsa: ${form.levels.length === 1 && firstReward?.name ? firstReward.name : firstSentence})`} />
                <textarea className="ct-input" rows={2} value={form.description} onChange={e => set('description', e.target.value)} maxLength={300}
                  placeholder="örn. Gece yarısı ışıkları kapat ve dayanabiliyorsan izle…" />
              </div>
            </Step>
          )}

          {selectedType && (
            <div style={{ padding: '.9rem 1rem', borderRadius: 12, background: 'var(--ct-bg-elevated)', border: '1px dashed var(--ct-border)' }}>
              <div style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)', marginBottom: '.45rem' }}>Kullanıcı önce bunu görecek, bitirince sıradaki seviyeye geçecek</div>
              <div style={{ fontWeight: 700, marginBottom: '.5rem' }}>
                {selectedType.emoji} {firstSentence.charAt(0).toUpperCase() + firstSentence.slice(1)}
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: '.35rem', flexWrap: 'wrap', fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>
                {form.levels.map((l, i) => {
                  const reward = rewardOf(l, tags)
                  return (
                    <span key={l.key} style={{ display: 'inline-flex', alignItems: 'center', gap: '.3rem' }}>
                      {i > 0 && <span style={{ color: 'var(--ct-text-dim)' }}>→</span>}
                      {l.target || '?'} {selectedType.unit}
                      {reward && <TagBadge tag={reward} size="sm" />}
                    </span>
                  )
                })}
              </div>
            </div>
          )}

          {editing === 'new' && (
            <p style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>Kaydettiğinizde tüm kullanıcılara "Yeni görev" bildirimi gönderilir.</p>
          )}
          {editing !== 'new' && editing && (
            <p style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>Kullanıcıların önceden kazandığı unvanlar seviyeler değişse de korunur.</p>
          )}
          <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end' }}>
            <button type="button" className="btn-ghost-ct" onClick={() => setEditing(null)}>İptal</button>
            <button type="submit" className="btn-primary-ct" disabled={saving || !selectedType}>{saving ? 'Kaydediliyor…' : 'Kaydet'}</button>
          </div>
        </form>
      </AppModal>

      <ConfirmDialog
        open={!!toDelete}
        title="Görevi Sil"
        message={toDelete ? `"${toDelete.title}" görevi silinecek ve kullanıcıların görev listesinden kalkacak. Daha önce kazanılan unvanlar kullanıcılarda kalır.` : ''}
        confirmLabel="Sil"
        danger
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      />
    </div>
  )
}
