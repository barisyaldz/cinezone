import { useCallback, useEffect, useRef, useState } from 'react'
import { getWatchTime, sendWatchTime, sendWatchTimeOnExit } from '../api/meApi'

const TICK_MS = 1000
const FLUSH_EVERY_SECONDS = 15
/** Bilgisayar uykuya geçip uyanırsa tek tikte saatlerce süre yazılmasın. */
const MAX_TICK_SECONDS = 2

/**
 * Gerçek izleme süresi sayacı. Filmin konumuna değil, ekranda gerçekten oynadığı
 * süreye bakar: ileri/geri sarma, 2x hız, aynı sahneyi tekrar izleme konumu değiştirir
 * ama sayacı etkilemez — sayaç yalnızca duvar saatiyle ilerler.
 *
 * Sayılır: video oynuyor, takılmıyor (buffer değil), sarma anında değil, sekme görünür.
 * Sayılmaz: duraklatıldı, bitti, yükleniyor, sekme arka planda / küçültülmüş.
 *
 * Bir filmden en fazla filmin süresi kadar kazanılır (100 dk'lık film → 100 dk); tekrar
 * izlemek süre eklemez, yarıda bırakıp sonra devam etmek eklemeye devam eder. Süre dolunca
 * sayaç durur.
 *
 * Biriken süre 15 sn'de bir, ayrıca duraklatınca, sekme gizlenince ve sayfadan çıkınca
 * sunucuya gönderilir. Sunucu da ayrıca gerçek geçen süreyle ve film süresiyle kırpar
 * (WatchTimeService), yani buradaki sayı yalnızca gösterim içindir.
 *
 * @returns {{ earnedSeconds: number|null, durationSeconds: number|null, full: boolean,
 *             counting: boolean, flush: () => void }}
 */
export default function useWatchTimer(videoRef, videoId, enabled) {
  const [savedSeconds, setSavedSeconds] = useState(null)      // sunucunun onayladığı kazanılan süre
  const [durationSeconds, setDurationSeconds] = useState(null)
  const [unsent, setUnsent] = useState(0)                      // gösterim: henüz gönderilmemiş kısım
  const [counting, setCounting] = useState(false)
  const full = savedSeconds != null && durationSeconds != null && savedSeconds >= durationSeconds
  const fullRef = useRef(false)
  fullRef.current = full
  const pending = useRef(0)       // henüz gönderilmemiş (kesirli) saniye
  const lastTick = useRef(null)
  const sinceFlush = useRef(0)

  const isPlayingOnScreen = useCallback(() => {
    const el = videoRef.current
    return !!el && !el.paused && !el.ended && !el.seeking
      && el.readyState >= 3 /* HAVE_FUTURE_DATA: takılmadan oynuyor */
      && document.visibilityState === 'visible'
  }, [videoRef])

  const applyServer = (data) => {
    if (!data) return
    setSavedSeconds(data.totalSeconds ?? 0)
    setDurationSeconds(data.durationSeconds ?? null)
  }

  // Açılışta bu filmden daha önce kazanılan süre.
  useEffect(() => {
    if (!enabled) return
    getWatchTime(videoId).then(r => applyServer(r.data)).catch(() => {})
  }, [enabled, videoId])

  const flush = useCallback((onExit = false) => {
    const whole = Math.floor(pending.current)
    if (!enabled || whole < 1) return
    pending.current -= whole
    sinceFlush.current = 0
    setUnsent(pending.current)
    if (onExit) {
      // Yanıt beklenmez; sekme geri gelince gösterge geri düşmesin diye iyimser ekle.
      sendWatchTimeOnExit(videoId, whole)
      setSavedSeconds(s => (s == null ? s : s + whole))
    } else {
      sendWatchTime(videoId, whole).then(r => applyServer(r.data)).catch(() => {})
    }
  }, [enabled, videoId])

  useEffect(() => {
    if (!enabled) return
    lastTick.current = performance.now()
    const timer = setInterval(() => {
      const now = performance.now()
      const delta = Math.min((now - lastTick.current) / 1000, MAX_TICK_SECONDS)
      lastTick.current = now
      // Bu filmin süresi dolduysa artık sayılmaz (sunucu da kabul etmez).
      const playing = isPlayingOnScreen() && !fullRef.current
      setCounting(playing)
      if (!playing) return
      pending.current += delta
      sinceFlush.current += delta
      setUnsent(pending.current)
      if (sinceFlush.current >= FLUSH_EVERY_SECONDS) flush()
    }, TICK_MS)

    const onHidden = () => { if (document.visibilityState === 'hidden') flush(true) }
    const onPageHide = () => flush(true)
    document.addEventListener('visibilitychange', onHidden)
    window.addEventListener('pagehide', onPageHide)
    return () => {
      clearInterval(timer)
      document.removeEventListener('visibilitychange', onHidden)
      window.removeEventListener('pagehide', onPageHide)
      flush(true)
    }
  }, [enabled, flush, isPlayingOnScreen])

  // Ekranda: onaylanan + henüz gönderilmemiş; film süresini geçmesin.
  const earnedSeconds = savedSeconds == null ? null
    : Math.floor(Math.min(savedSeconds + unsent, durationSeconds ?? Infinity))
  return { earnedSeconds, durationSeconds, full, counting, flush }
}
