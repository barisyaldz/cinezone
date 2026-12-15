import { useEffect, useRef, useState, useCallback } from 'react'
import { useParams, useSearchParams, useNavigate } from 'react-router-dom'
import { FiArrowLeft, FiAlertCircle } from 'react-icons/fi'
import { getSubtitles, getVideoFullDetail } from '../../api/videosApi'
import { usePageTitle } from '../../hooks/usePageTitle'
import { saveProgress } from '../../api/meApi'
import { useAuth } from '../../hooks/useAuth'
import AppSpinner from '../../components/common/AppSpinner'
import useWatchTimer from '../../hooks/useWatchTimer'
import { formatDuration, resumePosition } from '../../utils/formatters'

const SAVE_INTERVAL_MS = 30_000
const SEEK_SECONDS = 30
const RESUME_NOTICE_MS = 8_000
const SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 2]

export default function WatchPage() {
  const { id } = useParams()
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const { isAuthenticated } = useAuth()
  const mode = searchParams.get('mode')

  const [video, setVideo] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [showBar, setShowBar] = useState(true)
  const [seekHint, setSeekHint] = useState(null) // 'back' | 'forward' | null
  const [showShortcuts, setShowShortcuts] = useState(true)
  const [resumeAt, setResumeAt] = useState(0)            // kayıtlı konum; 0 = baştan
  const [resumeNotice, setResumeNotice] = useState(false)
  const [subtitles, setSubtitles] = useState([])
  const [speed, setSpeed] = useState(1)

  const videoRef = useRef(null)
  const hideBarTimer = useRef(null)
  const saveTimer = useRef(null)
  const seekHintTimer = useRef(null)
  const shortcutTimer = useRef(null)
  const resumeTimer = useRef(null)

  // Gerçek izleme süresi (görevler ve istatistikler bunu sayar; konum/ileri sarma değil).
  const watchEnabled = isAuthenticated && mode !== 'trailer' && !!video?.localVideoUrl
  const watch = useWatchTimer(videoRef, id, watchEnabled)

  useEffect(() => {
    getVideoFullDetail(id)
      .then(r => {
        setResumeAt(resumePosition(r.data?.detail?.myState?.progress))
        setVideo(r.data?.detail?.video || null)
      })
      .catch(() => setError('Video yüklenemedi'))
      .finally(() => setLoading(false))
  }, [id])

  usePageTitle(video?.title)

  useEffect(() => {
    if (mode === 'trailer') return
    getSubtitles(id).then(r => setSubtitles(r.data || [])).catch(() => setSubtitles([]))
  }, [id, mode])

  const changeSpeed = (value) => {
    setSpeed(value)
    if (videoRef.current) videoRef.current.playbackRate = value
  }

  const resetHideBar = useCallback(() => {
    setShowBar(true)
    clearTimeout(hideBarTimer.current)
    hideBarTimer.current = setTimeout(() => setShowBar(false), 3500)
  }, [])

  useEffect(() => {
    resetHideBar()
    // Klavye kısayol ipucunu 4 saniye sonra gizle
    shortcutTimer.current = setTimeout(() => setShowShortcuts(false), 4000)
    return () => {
      clearTimeout(hideBarTimer.current)
      clearTimeout(shortcutTimer.current)
    }
  }, [resetHideBar])

  const doSave = useCallback(() => {
    if (!isAuthenticated || mode === 'trailer') return
    const el = videoRef.current
    if (!el || !el.duration || el.currentTime < 5) return
    saveProgress(id, Math.floor(el.currentTime), Math.floor(el.duration)).catch(() => {})
  }, [id, isAuthenticated, mode])

  useEffect(() => {
    if (mode === 'trailer' || !isAuthenticated) return
    saveTimer.current = setInterval(doSave, SAVE_INTERVAL_MS)
    return () => { clearInterval(saveTimer.current); doSave() }
  }, [doSave, mode, isAuthenticated])

  // Süre bilinince, oynatma başlamadan kaldığı yere gider.
  const resume = useCallback(() => {
    const el = videoRef.current
    if (!el || !resumeAt || resumeAt >= el.duration) return
    el.currentTime = resumeAt
    setResumeNotice(true)
    resumeTimer.current = setTimeout(() => setResumeNotice(false), RESUME_NOTICE_MS)
  }, [resumeAt])

  useEffect(() => () => clearTimeout(resumeTimer.current), [])

  const restart = () => {
    const el = videoRef.current
    if (el) { el.currentTime = 0; el.play().catch(() => {}) }
    setResumeNotice(false)
  }

  const flashSeekHint = useCallback((dir) => {
    setSeekHint(dir)
    clearTimeout(seekHintTimer.current)
    seekHintTimer.current = setTimeout(() => setSeekHint(null), 800)
  }, [])

 
  useEffect(() => {
    if (mode === 'trailer') return
    const onKey = (e) => {
      const el = videoRef.current
      if (!el) return
      if (['INPUT', 'TEXTAREA', 'SELECT'].includes(e.target.tagName)) return

      if (e.key === 'ArrowRight') {
        el.currentTime = Math.min(el.currentTime + SEEK_SECONDS, el.duration || 0)
        flashSeekHint('forward')
        resetHideBar()
        e.preventDefault()
      } else if (e.key === 'ArrowLeft') {
        el.currentTime = Math.max(el.currentTime - SEEK_SECONDS, 0)
        flashSeekHint('back')
        resetHideBar()
        e.preventDefault()
      } else if (e.key === ' ' || e.key === 'k') {
        el.paused ? el.play() : el.pause()
        resetHideBar()
        e.preventDefault()
      } else if (e.key === 'f') {
        if (document.fullscreenElement) document.exitFullscreen()
        else el.requestFullscreen?.()
        e.preventDefault()
      }
    }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [mode, flashSeekHint, resetHideBar])

 //Loading durumu
  if (loading) return (
    <div style={centeredFull}>
      <AppSpinner text="Yükleniyor…" />
    </div>
  )

  if (error || !video) return (
    <ErrorScreen msg={error || 'Video bulunamadı'} onBack={() => navigate(-1)} />
  )

  const isTrailer = mode === 'trailer'
  const src = video.localVideoUrl
  const youtubeId = video.youtubeTrailerId
  const embedUrl = youtubeId
    ? `https://www.youtube-nocookie.com/embed/${youtubeId}?autoplay=1&rel=0&modestbranding=1&playsinline=1&color=white`
    : null

  if (isTrailer && !embedUrl) return (
    <ErrorScreen msg="Bu film için fragman bulunamadı" onBack={() => navigate(-1)} />
  )
  if (!isTrailer && !src) return (
    <ErrorScreen msg="Bu film için yerel video dosyası bulunamadı" onBack={() => navigate(-1)} />
  )

  return (
    <div
      style={{ position: 'fixed', inset: 0, background: '#000', display: 'flex', flexDirection: 'column', zIndex: 9999 }}
      onMouseMove={resetHideBar}
      onTouchStart={resetHideBar}
    >
    
      <div style={{
        position: 'absolute', top: 0, left: 0, right: 0, zIndex: 20,
        background: 'linear-gradient(to bottom, rgba(0,0,0,.88) 0%, transparent 100%)',
        padding: '1rem 1.5rem',
        display: 'flex', alignItems: 'center', gap: '1rem',
        transition: 'opacity .35s',
        opacity: showBar ? 1 : 0,
        pointerEvents: showBar ? 'auto' : 'none',
      }}>
        <button onClick={() => { doSave(); watch.flush(); navigate(-1) }} style={backBtn}>
          <FiArrowLeft size={16} /> Geri
        </button>
        <div style={{ flex: 1 }}>
          <div style={{ color: '#fff', fontWeight: 700, fontSize: '1rem' }}>{video.title}</div>
          <div style={{ color: 'rgba(255,255,255,.5)', fontSize: '.75rem' }}>
            {isTrailer ? 'Fragman' : 'Film'}
          </div>
        </div>
        {watchEnabled && <WatchCounter watch={watch} />}
        {!isTrailer && (
          <select value={speed} aria-label="Oynatma hızı" title="Oynatma hızı" style={{ ...backBtn, colorScheme: 'dark' }}
            onChange={e => { changeSpeed(Number(e.target.value)); e.target.blur() }}>
            {SPEEDS.map(s => <option key={s} value={s} style={{ color: '#000', background: '#fff' }}>{s === 1 ? 'Normal hız' : `${String(s).replace('.', ',')}x`}</option>)}
          </select>
        )}
      </div>

      
      {!isTrailer && showShortcuts && (
        <div style={{
          position: 'absolute', top: '50%', left: '50%',
          transform: 'translate(-50%, -50%)',
          zIndex: 18, pointerEvents: 'none',
          display: 'flex', flexDirection: 'column', gap: '.75rem', alignItems: 'center',
          animation: 'shortcutFadeOut 4s ease-out forwards',
        }}>
          <div style={{
            background: 'rgba(0,0,0,.72)', backdropFilter: 'blur(8px)',
            border: '1px solid rgba(255,255,255,.15)',
            borderRadius: 16, padding: '1.25rem 2rem',
            display: 'flex', flexDirection: 'column', gap: '.6rem', alignItems: 'flex-start',
          }}>
            <div style={{ color: 'rgba(255,255,255,.5)', fontSize: '.7rem', fontWeight: 700, letterSpacing: '.08em', textTransform: 'uppercase', marginBottom: '.25rem' }}>Klavye Kısayolları</div>
            {[
              { key: '← →', desc: '30 saniye geri / ileri' },
              { key: 'Space / K', desc: 'Oynat / Durdur' },
              { key: 'F', desc: 'Tam Ekran' },
            ].map(s => (
              <div key={s.key} style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
                <span style={{
                  background: 'rgba(255,255,255,.15)', border: '1px solid rgba(255,255,255,.25)',
                  borderRadius: 6, padding: '.2rem .6rem',
                  color: '#fff', fontSize: '.85rem', fontWeight: 700, fontFamily: 'monospace',
                  minWidth: 80, textAlign: 'center',
                }}>{s.key}</span>
                <span style={{ color: 'rgba(255,255,255,.75)', fontSize: '.9rem' }}>{s.desc}</span>
              </div>
            ))}
          </div>
        </div>
      )}

     
      {resumeNotice && (
        <div role="status" style={{
          position: 'absolute', bottom: 96, left: '50%', transform: 'translateX(-50%)', zIndex: 19,
          display: 'flex', alignItems: 'center', gap: '1rem', whiteSpace: 'nowrap',
          background: 'rgba(0,0,0,.8)', border: '1px solid rgba(255,255,255,.18)',
          borderRadius: 12, padding: '.6rem .7rem .6rem 1.1rem', color: '#fff', fontSize: '.9rem',
        }}>
          <span>Kaldığın yerden devam ediyor: <strong>{formatDuration(resumeAt)}</strong></span>
          <button onClick={restart} style={backBtn}>Baştan başlat</button>
        </div>
      )}

      {seekHint === 'back' && (
        <SeekOverlay side="left" label="30 sn geri" />
      )}
      {seekHint === 'forward' && (
        <SeekOverlay side="right" label="30 sn ileri" />
      )}

     
      <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        {isTrailer ? (
          <iframe
            src={embedUrl}
            title={video.title}
            style={{ width: '100%', height: '100%', border: 'none' }}
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
            allowFullScreen
          />
        ) : (
          <video
            ref={videoRef}
            src={src}
            controls
            autoPlay
            onLoadedMetadata={resume}
            onRateChange={e => setSpeed(e.currentTarget.playbackRate)}
            onPause={() => { doSave(); watch.flush() }}
            onEnded={() => { doSave(); watch.flush() }}
            style={{ width: '100%', height: '100%', maxHeight: '100vh', background: '#000' }}
          >
            {subtitles.map((s, i) => (
              <track key={s.lang} kind="subtitles" src={s.url} srcLang={s.lang} label={s.label} default={i === 0} />
            ))}
            Tarayıcınız bu videoyu oynatamıyor.
          </video>
        )}
      </div>
    </div>
  )
}


const clock = (sec) => {
  const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = sec % 60
  const mm = String(m).padStart(h ? 2 : 1, '0'), ss = String(s).padStart(2, '0')
  return h ? `${h}:${mm}:${ss}` : `${mm}:${ss}`
}

/**
 * Üst çubukta gerçek izleme sayacı: bu filmden kazanılan süre / filmin süresi.
 * Yalnızca film oynarken ilerler; film süresi dolunca durur.
 */
function WatchCounter({ watch }) {
  if (watch.earnedSeconds == null) return null
  const { earnedSeconds, durationSeconds, full, counting } = watch
  const dot = full ? '#22c55e' : counting ? '#22c55e' : 'rgba(255,255,255,.35)'
  const status = full ? '✓ bu filmin süresi tamamlandı' : counting ? 'sayılıyor' : 'sayaç durdu'
  return (
    <div
      title="Görevler ve istatistikler bu süreyi sayar. Bir filmden en fazla filmin süresi kadar kazanılır; ileri sarma, hızlandırma veya tekrar izleme süre eklemez."
      style={{
        display: 'flex', alignItems: 'center', gap: '.5rem', flexShrink: 0,
        background: full ? 'rgba(34,197,94,.15)' : 'rgba(255,255,255,.1)',
        border: `1px solid ${full ? 'rgba(34,197,94,.45)' : 'rgba(255,255,255,.18)'}`,
        borderRadius: 999, padding: '.3rem .8rem', color: '#fff', fontSize: '.8rem',
      }}
    >
      <span style={{ width: 8, height: 8, borderRadius: '50%', background: dot }} />
      <span style={{ fontVariantNumeric: 'tabular-nums', fontWeight: 700 }}>
        {clock(earnedSeconds)}{durationSeconds != null && <span style={{ color: 'rgba(255,255,255,.55)', fontWeight: 400 }}> / {clock(durationSeconds)}</span>}
      </span>
      <span style={{ color: 'rgba(255,255,255,.6)' }}>{status}</span>
    </div>
  )
}

function SeekOverlay({ side, label }) {
  const isLeft = side === 'left'
  return (
    <div style={{
      position: 'absolute',
      [isLeft ? 'left' : 'right']: 0,
      top: 0, bottom: 0,
      width: '30%',
      display: 'flex', alignItems: 'center',
      justifyContent: isLeft ? 'flex-start' : 'flex-end',
      padding: '0 2.5rem',
      zIndex: 15,
      pointerEvents: 'none',
      animation: 'seekFlash .8s ease-out forwards',
    }}>
      <div style={{
        background: 'rgba(255,255,255,.18)',
        borderRadius: '50%',
        width: 80, height: 80,
        display: 'flex', flexDirection: 'column',
        alignItems: 'center', justifyContent: 'center',
        backdropFilter: 'blur(4px)',
        border: '2px solid rgba(255,255,255,.25)',
      }}>
        <span style={{ fontSize: '1.6rem', color: '#fff', lineHeight: 1 }}>
          {isLeft ? '«' : '»'}
        </span>
        <span style={{ fontSize: '.65rem', color: 'rgba(255,255,255,.85)', marginTop: '.15rem', textAlign: 'center', lineHeight: 1.2 }}>
          {label}
        </span>
      </div>
    </div>
  )
}

function ErrorScreen({ msg, onBack }) {
  return (
    <div style={{ ...centeredFull, flexDirection: 'column', color: '#fff', gap: '1rem' }}>
      <FiAlertCircle size={48} style={{ color: '#ef4444' }} />
      <p>{msg}</p>
      <button onClick={onBack} style={backBtn}><FiArrowLeft style={{ marginRight: '.4rem' }} /> Geri Dön</button>
    </div>
  )
}

const centeredFull = {
  minHeight: '100vh', background: '#000',
  display: 'flex', alignItems: 'center', justifyContent: 'center',
}

const backBtn = {
  background: 'rgba(255,255,255,.12)', border: '1px solid rgba(255,255,255,.2)',
  color: '#fff', borderRadius: 8, cursor: 'pointer',
  display: 'flex', alignItems: 'center', gap: '.4rem',
  padding: '.4rem .9rem', fontSize: '.88rem', backdropFilter: 'blur(6px)',
}
