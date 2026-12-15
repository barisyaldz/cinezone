import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import * as adminApi from '../../api/adminApi'
import AppSpinner from '../../components/common/AppSpinner'
import { FiArrowLeft, FiSave, FiFilm } from 'react-icons/fi'

const EMPTY = { title: '', description: '', genre: '', rating: '', releaseDate: '', tmdbId: '', youtubeTrailerId: '', posterPath: '', backdropPath: '', durationMinutes: '', localVideoPath: '' }

export default function AdminVideoFormPage() {
  const { videoId } = useParams()
  const navigate = useNavigate()
  const isEdit = !!videoId
  const [form, setForm] = useState(EMPTY)
  const [loading, setLoading] = useState(false)
  const [fetchLoading, setFetchLoading] = useState(isEdit)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  useEffect(() => {
    if (!isEdit) return
    setFetchLoading(true)
    adminApi.getAdminVideo(videoId).then(r => {
      const v = r.data
      setForm({
        title: v.title || '', description: v.description || '', genre: v.genre || '',
        rating: v.rating ?? '', releaseDate: v.releaseDate || '', tmdbId: v.tmdbId || '',
        youtubeTrailerId: v.youtubeTrailerId || '', posterPath: v.posterPath || '', backdropPath: v.backdropPath || '',
        durationMinutes: v.durationMinutes ?? '', localVideoPath: v.localVideoPath || '',
      })
    }).catch(() => setError('Video yüklenemedi')).finally(() => setFetchLoading(false))
  }, [videoId, isEdit])

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))

  const handleSubmit = async (e) => {
    e.preventDefault(); setError(''); setLoading(true)
    try {
      const payload = {
        ...form,
        rating: form.rating !== '' ? Number(form.rating) : undefined,
        tmdbId: form.tmdbId !== '' ? Number(form.tmdbId) : undefined,
        durationMinutes: form.durationMinutes !== '' ? Number(form.durationMinutes) : undefined,
      }
      if (isEdit) { await adminApi.updateVideo(videoId, payload); setSuccess('Video güncellendi!') }
      else { await adminApi.createVideo(payload); setSuccess('Video oluşturuldu!'); setTimeout(() => navigate('/admin/videos'), 1500) }
    } catch (err) { setError(err.response?.data?.message || 'İşlem başarısız') }
    setLoading(false)
  }

  if (fetchLoading) return <AppSpinner />

  const Field = ({ label, k, type = 'text', placeholder = '', min, max, step }) => (
    <div style={{ marginBottom: '1.1rem' }}>
      <label className="ct-label">{label}</label>
      <input type={type} className="ct-input" placeholder={placeholder} value={form[k]} onChange={e => set(k, e.target.value)} min={min} max={max} step={step} />
    </div>
  )

  return (
    <div style={{ maxWidth: 700 }}>
      <button className="btn-ghost-ct" onClick={() => navigate('/admin/videos')} style={{ marginBottom: '1.5rem' }}><FiArrowLeft /> Geri</button>
      <div className="page-header">
        <h1><FiFilm /> {isEdit ? 'Videoyu Düzenle' : 'Yeni Video Ekle'}</h1>
      </div>
      {error && <div className="ct-alert ct-alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}
      {success && <div className="ct-alert ct-alert-success" style={{ marginBottom: '1rem' }}>{success}</div>}
      <div className="ct-card" style={{ padding: '2rem' }}>
        <form onSubmit={handleSubmit}>
          <Field label="Başlık *" k="title" placeholder="Film başlığı" />
          <div style={{ marginBottom: '1.1rem' }}>
            <label className="ct-label">Açıklama</label>
            <textarea className="ct-input" style={{ minHeight: 100, resize: 'vertical' }} placeholder="Film açıklaması…" value={form.description} onChange={e => set('description', e.target.value)} />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem' }}>
            <Field label="Tür" k="genre" placeholder="Action, Drama…" />
            <Field label="Puan (0-10)" k="rating" type="number" min={0} max={10} step={0.1} placeholder="7.5" />
            <Field label="Yayın Tarihi" k="releaseDate" type="date" />
            <Field label="TMDB ID" k="tmdbId" type="number" placeholder="12345" />
          </div>
          <Field label="YouTube Trailer ID" k="youtubeTrailerId" placeholder="dQw4w9WgXcQ" />
          <Field label="Poster Path (TMDB)" k="posterPath" placeholder="/abc123.jpg" />
          <Field label="Backdrop Path (TMDB)" k="backdropPath" placeholder="/xyz789.jpg" />
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem' }}>
            <Field label="Süre (dakika)" k="durationMinutes" type="number" min={1} max={600} placeholder="120" />
            <Field label="Yerel Video Dosyası" k="localVideoPath" placeholder="film.mp4" />
          </div>
          <div style={{ display: 'flex', gap: '1rem', marginTop: '.5rem' }}>
            <button type="submit" className="btn-primary-ct" disabled={loading || !form.title.trim()} style={{ padding: '.7rem 1.75rem' }}>
              <FiSave /> {loading ? 'Kaydediliyor…' : isEdit ? 'Güncelle' : 'Oluştur'}
            </button>
            <button type="button" className="btn-ghost-ct" onClick={() => navigate('/admin/videos')}>İptal</button>
          </div>
        </form>
      </div>
    </div>
  )
}
