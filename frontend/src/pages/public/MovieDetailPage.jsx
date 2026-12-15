import { useEffect, useState } from 'react'
import { useParams, useNavigate, useLocation, Link } from 'react-router-dom'
import { useDispatch, useSelector } from 'react-redux'
import { fetchVideoFullDetail } from '../../features/videos/videosSlice'
import { fetchVideoState } from '../../features/me/meSlice'
import * as meApi from '../../api/meApi'
import { getVideoComments, getCommentReplies, getVideoExtras } from '../../api/videosApi'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import VideoGrid from '../../components/video/VideoGrid'
import StarRating from '../../components/video/StarRating'
import { PLACEHOLDER_BACKDROP, PLACEHOLDER_POSTER } from '../../utils/constants'
import { formatRating, formatYear, formatProgressPercent, formatTimeAgo, formatPositionLabel, resumePosition } from '../../utils/formatters'
import { FiHeart, FiBookmark, FiStar, FiMessageSquare, FiPlay, FiCheck, FiSend, FiUser, FiFlag, FiEye, FiEyeOff, FiLock, FiAlertTriangle, FiEdit2, FiTrash2, FiShare2 } from 'react-icons/fi'
import { useAuth } from '../../hooks/useAuth'
import * as mustWatchApi from '../../api/mustWatchApi'
import * as reportsApi from '../../api/reportsApi'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import CommentEditor from '../../components/common/CommentEditor'
import { setCommentSpoiler } from '../../api/commentModerationApi'
import { toast } from '../../utils/toast'
import { usePageTitle } from '../../hooks/usePageTitle'
import MovieCast from '../../components/video/MovieCast'
import { commentBlock, restrictionText } from '../../utils/restrictions'

/** 780 → "13 dk", 6134 → "1 sa 42 dk" (sunucudaki WatchGateService.minutes ile aynı). */
const fmtMin = (sec) => {
  const m = Math.floor((sec || 0) / 60)
  return m < 60 ? `${m} dk` : `${Math.floor(m / 60)} sa ${m % 60} dk`
}

/**
 * Yorum metni. Admin spoiler olarak işaretlediyse bulanık gösterilir; üstte uyarı,
 * altta "Yine de göster" düğmesi olur. Açılan yorum yalnızca bu sayfa açıkken açık kalır.
 */
function CommentBody({ c, revealed, onReveal, className, style }) {
  if (!c.spoiler || revealed) return <p className={className} style={style}>{c.comment}</p>
  return (
    <div style={{ marginTop: '.4rem' }}>
      <div style={{ fontSize: '.8rem', color: 'var(--ct-warning)', display: 'flex', alignItems: 'center', gap: '.35rem', fontWeight: 600 }}>
        <FiAlertTriangle size={13} /> Bu yorum spoiler içermektedir.
      </div>
      <p className={className} aria-hidden="true"
        style={{ ...style, filter: 'blur(6px)', userSelect: 'none', pointerEvents: 'none', margin: '.35rem 0' }}>
        {c.comment}
      </p>
      <button type="button" className="btn-outline-ct" onClick={onReveal}
        style={{ fontSize: '.78rem', padding: '.25rem .65rem', display: 'inline-flex', alignItems: 'center', gap: '.3rem' }}>
        <FiEye size={12} /> Yine de göster
      </button>
    </div>
  )
}

export default function MovieDetailPage() {
  const { id } = useParams()
  const dispatch = useDispatch()
  const navigate = useNavigate()
  const location = useLocation()
  const { user, isAuthenticated, isAdmin } = useAuth()
  const { currentDetail, loading, error } = useSelector(s => s.videos)
  const { videoStates } = useSelector(s => s.me)
  const state = videoStates[id]

  const [liked, setLiked] = useState(false)
  const [inWatchlist, setInWatchlist] = useState(false)
  const [inMustWatch, setInMustWatch] = useState(false)
  const [myRating, setMyRating] = useState(null)
  const [comment, setComment] = useState('')
  const [comments, setComments] = useState([])
  const [commentMeta, setCommentMeta] = useState({ page: 0, totalPages: 1 })
  const [submitting, setSubmitting] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)
  const [commentLikes, setCommentLikes] = useState({})   // commentId → { liked, count }
  const [replyStates, setReplyStates] = useState({})     // commentId → { open, text, replies, loaded, submitting }
  const [reportDialog, setReportDialog] = useState({ open: false, type: '', targetId: null, targetLabel: '' })
  const [reportMsg, setReportMsg] = useState('')
  const [reportLoading, setReportLoading] = useState(false)
  // İzleme şartı: yorum/yanıt/beğeni/puan için 20 dk, "Mutlaka İzle" için %75 gerçek izleme.
  // null iken (yükleniyor/hata) arayüz kilitlemez; kural zaten sunucuda uygulanıyor.
  const [gate, setGate] = useState(null)
  // Aktif yorum yasağı / timeout varsa yorum ve yanıt alanı kilitli gösterilir.
  const [restrictions, setRestrictions] = useState([])
  const [revealed, setRevealed] = useState({})   // commentId → spoiler açıldı mı

  const [editingId, setEditingId] = useState(null)
  const [deletingComment, setDeletingComment] = useState(null)

  const loadGate = () => {
    meApi.getWatchGate(id).then(r => setGate(r.data)).catch(() => setGate(null))
  }

  useEffect(() => {
    dispatch(fetchVideoFullDetail(id))
    setGate(null)
    if (isAuthenticated) {
      dispatch(fetchVideoState(id))
      mustWatchApi.checkMustWatch(id).then(r => setInMustWatch(r.data.inMustWatch)).catch(() => {})
      loadGate()
      meApi.getMyRestrictions().then(r => setRestrictions(r.data || [])).catch(() => setRestrictions([]))
    }
  }, [dispatch, id, isAuthenticated])

  // Oyuncu ve yönetmen bilgisi ayrı gelir: TMDB beklenirken sayfa bekletilmez.
  const [extras, setExtras] = useState(null)
  useEffect(() => {
    let stale = false
    setExtras(null)
    getVideoExtras(id).then(r => { if (!stale) setExtras(r.data) }).catch(() => {})
    return () => { stale = true }
  }, [id])

  const loadedVideo = currentDetail?.detail?.video
  usePageTitle(String(loadedVideo?.id) === String(id) ? loadedVideo.title : null)

  const handleShare = async () => {
    const url = `${window.location.origin}/movies/${id}`
    try {
      // Telefonda sistemin paylaş menüsü, bilgisayarda panoya kopyalama.
      if (navigator.share && matchMedia('(pointer: coarse)').matches) await navigator.share({ title: loadedVideo?.title, url })
      else { await navigator.clipboard.writeText(url); notify('Film bağlantısı kopyalandı.') }
    } catch (e) { if (e.name !== 'AbortError') notify('Bağlantı kopyalanamadı.', true) }
  }

  // Film başka sekmede izlenirken bu sayfaya dönülünce kilitler güncellensin.
  useEffect(() => {
    if (!isAuthenticated) return
    const onFocus = () => loadGate()
    window.addEventListener('focus', onFocus)
    return () => window.removeEventListener('focus', onFocus)
  }, [id, isAuthenticated])

  useEffect(() => {
    if (state) {
      setLiked(state.liked)
      setInWatchlist(state.inWatchlist)
      setMyRating(state.myRating)
    }
  }, [state])

  useEffect(() => {
    if (currentDetail) {
      // Her zaman API'den çek (likeCount, replyCount, likedByMe için)
      getVideoComments(id, 0, 10).then(r => {
        const data = r.data
        setComments(data.content || [])
        setCommentMeta({ page: 0, totalPages: data.totalPages || 1 })
        initCommentLikes(data.content || [])
      }).catch(() => {})
    }
  }, [currentDetail])

  const initCommentLikes = (list) => {
    setCommentLikes(prev => {
      const next = { ...prev }
      list.forEach(c => {
        if (!next[c.id]) next[c.id] = { liked: c.likedByMe || false, count: c.likeCount || 0 }
      })
      return next
    })
  }

  const loadMoreComments = async () => {
    setLoadingMore(true)
    try {
      const nextPage = commentMeta.page + 1
      const res = await getVideoComments(id, nextPage, 10)
      const newComments = res.data.content || []
      setComments(prev => [...prev, ...newComments])
      setCommentMeta({ page: nextPage, totalPages: res.data.totalPages || 1 })
      initCommentLikes(newComments)
    } catch {}
    setLoadingMore(false)
  }

  const handleCommentLike = async (commentId) => {
    const current = commentLikes[commentId] || { liked: false, count: 0 }
    const wasLiked = current.liked
    setCommentLikes(prev => ({ ...prev, [commentId]: { liked: !wasLiked, count: wasLiked ? current.count - 1 : current.count + 1 } }))
    try {
      if (wasLiked) await meApi.unlikeComment(commentId)
      else await meApi.likeComment(commentId)
    } catch {
      setCommentLikes(prev => ({ ...prev, [commentId]: current }))
    }
  }

  const toggleReplies = async (commentId) => {
    setReplyStates(prev => {
      const cur = prev[commentId] || { open: false, text: '', replies: [], loaded: false, submitting: false }
      const nextOpen = !cur.open
      if (nextOpen && !cur.loaded) {
        getCommentReplies(id, commentId).then(r => {
          const replies = r.data || []
          setReplyStates(p => ({ ...p, [commentId]: { ...p[commentId], replies, loaded: true } }))
          initCommentLikes(replies)
        }).catch(() => {})
      }
      return { ...prev, [commentId]: { ...cur, open: nextOpen } }
    })
  }

  const handleReply = async (commentId) => {
    const cur = replyStates[commentId]
    if (!cur?.text?.trim()) return
    if (interactLocked) { notify(lockText('Yanıt vermek'), true); return }
    setReplyStates(prev => ({ ...prev, [commentId]: { ...prev[commentId], submitting: true } }))
    try {
      const res = await meApi.addReply(commentId, cur.text.trim())
      const newReply = res.data
      setReplyStates(prev => ({
        ...prev,
        [commentId]: { ...prev[commentId], text: '', submitting: false, replies: [...(prev[commentId].replies || []), newReply], loaded: true }
      }))
      setComments(prev => prev.map(c => c.id === commentId ? { ...c, replyCount: (c.replyCount || 0) + 1 } : c))
    } catch (e) {
      setReplyStates(prev => ({ ...prev, [commentId]: { ...prev[commentId], submitting: false } }))
      notify(errMsg(e, 'Yanıt gönderilemedi'), true)
    }
  }

  const notify = (msg, isError = false) => toast(msg, isError ? 'error' : 'success')
  /** Sunucunun Türkçe mesajı (örn. "Beğenmek için bu filmi en az 20 dk izlemelisin…"). */
  const errMsg = (e, fallback) => e?.response?.data?.message || fallback

  const handleLike = async () => {
    if (!liked && interactLocked) { notify(lockText('Beğenmek'), true); return }
    try {
      if (liked) { await meApi.unlikeVideo(id); setLiked(false); notify('Beğeni kaldırıldı') }
      else { await meApi.likeVideo(id); setLiked(true); notify('Beğenildi!') }
    } catch (e) { notify(errMsg(e, 'İşlem başarısız'), true) }
  }

  const handleWatchlist = async () => {
    try {
      if (inWatchlist) { await meApi.removeFromWatchlist(id); setInWatchlist(false); notify('İzleme listesinden kaldırıldı') }
      else { await meApi.addToWatchlist(id); setInWatchlist(true); notify('İzleme listesine eklendi!') }
    } catch (e) { notify(errMsg(e, 'İşlem başarısız'), true) }
  }

  const handleRate = async (rating) => {
    if (interactLocked) { notify(lockText('Puanlamak'), true); return }
    try {
      await meApi.rateVideo(id, rating)
      setMyRating(rating)
      notify(`${rating}/10 olarak puanlandı!`)
    } catch (e) { notify(errMsg(e, 'Puanlama başarısız'), true) }
  }

  const handleMustWatch = async () => {
    if (!inMustWatch && mustWatchLocked) { notify(mustWatchLockText(), true); return }
    try {
      if (inMustWatch) { await mustWatchApi.removeFromMustWatch(id); setInMustWatch(false); notify('Mutlaka İzle listesinden çıkarıldı') }
      else { await mustWatchApi.addToMustWatch(id); setInMustWatch(true); notify('Mutlaka İzle listesine eklendi!') }
    } catch (e) { notify(errMsg(e, 'İşlem başarısız'), true) }
  }

  const reveal = (commentId) => setRevealed(prev => ({ ...prev, [commentId]: true }))

  /** Yorum ya da yanıttaki alanları ekranda günceller. */
  const patchComment = (commentId, changes) => {
    const patch = (x) => x.id === commentId ? { ...x, ...changes } : x
    setComments(prev => prev.map(patch))
    setReplyStates(prev => Object.fromEntries(Object.entries(prev)
      .map(([k, v]) => [k, { ...v, replies: (v.replies || []).map(patch) }])))
  }

  const handleDeleteComment = async () => {
    const target = deletingComment
    setDeletingComment(null)
    try {
      await meApi.deleteMyComment(target.id)
      if (target.parentId) {
        setReplyStates(prev => ({ ...prev, [target.parentId]: { ...prev[target.parentId], replies: prev[target.parentId].replies.filter(r => r.id !== target.id) } }))
        setComments(prev => prev.map(c => c.id === target.parentId ? { ...c, replyCount: Math.max(0, (c.replyCount || 0) - 1) } : c))
      } else {
        setComments(prev => prev.filter(c => c.id !== target.id))
        loadGate() // yorum hakkı geri gelir
      }
      notify(target.parentId ? 'Yanıtın silindi.' : 'Yorumun silindi.')
    } catch (e) { notify(errMsg(e, 'Yorum silinemedi'), true) }
  }

  /** Admin: yorumu spoiler olarak işaretle / işareti kaldır. Ana yorum ve yanıtlarda çalışır. */
  const toggleSpoiler = async (c) => {
    try {
      const res = await setCommentSpoiler(c.id, !c.spoiler)
      const spoiler = res.data.spoiler
      patchComment(c.id, { spoiler })
      if (spoiler) setRevealed(prev => ({ ...prev, [c.id]: false }))
      notify(spoiler ? 'Yorum spoiler olarak işaretlendi, yazarına bildirim gönderildi.' : 'Spoiler işareti kaldırıldı.')
    } catch (e) { notify(errMsg(e, 'İşlem başarısız'), true) }
  }

  const openReport = (type, targetId, targetLabel) => {
    setReportMsg('')
    setReportDialog({ open: true, type, targetId, targetLabel })
  }
  const closeReport = () => setReportDialog({ open: false, type: '', targetId: null, targetLabel: '' })
  const handleReport = async () => {
    if (reportMsg.trim().length < 10) return
    setReportLoading(true)
    try {
      await reportsApi.submitReport({ type: reportDialog.type, targetId: reportDialog.targetId, message: reportMsg })
      notify('Bildiriminiz iletildi. Teşekkürler!')
      closeReport()
    } catch (e) { notify(errMsg(e, 'Bildirim gönderilemedi'), true) }
    setReportLoading(false)
  }

  const handleComment = async (e) => {
    e.preventDefault()
    if (!comment.trim()) return
    setSubmitting(true)
    try {
      const res = await meApi.addComment(id, comment.trim())
      const newComment = res.data || { id: Date.now(), comment: comment.trim(), createdAt: new Date().toISOString(), userDisplayName: 'Sen', likeCount: 0, replyCount: 0, likedByMe: false }
      setComments(prev => [newComment, ...prev])
      setComment('')
      setGate(g => g ? { ...g, myCommentCount: g.myCommentCount + 1 } : g)
      notify('Yorum eklendi!')
    } catch (e) { notify(errMsg(e, 'Yorum eklenemedi'), true) }
    setSubmitting(false)
  }

  // ---- izleme şartı (gate) ----
  const interactLocked = !!gate && !gate.canInteract
  const mustWatchLocked = !!gate && !gate.canMustWatch
  const commentQuotaFull = !!gate && gate.myCommentCount >= gate.maxComments
  const banned = commentBlock(restrictions)
  const interactLeft = gate ? Math.max(0, gate.interactRequiredSeconds - gate.watchedSeconds) : 0
  const lockText = (action) =>
    `${action} için bu filmi en az ${fmtMin(gate.interactRequiredSeconds)} izlemelisin (kalan ${fmtMin(interactLeft)}).`
  const mustWatchLockText = () => gate.mustWatchRequiredSeconds == null
    ? 'Bu filmin süresi bilinmediği için Mutlaka İzle listesine eklenemez.'
    : `Mutlaka İzle listesine eklemek için filmin %75'ini (${fmtMin(gate.mustWatchRequiredSeconds)}) izlemelisin. Şu an: ${fmtMin(gate.watchedSeconds)}.`

  if (loading) return <AppSpinner text="Film yükleniyor…" />
  if (error) return <div className="ct-alert ct-alert-error" style={{ margin: '2rem' }}>{error}</div>
  if (!currentDetail) return null

  const { detail } = currentDetail
  if (!detail) return null

  const { video, stats, myState, similar } = detail
  const backdrop = video.backdropUrl || video.posterUrl || PLACEHOLDER_BACKDROP
  const progress = myState?.progress
  const hasTrailer = !!video.youtubeTrailerId
  const hasLocalVideo = !!video.localVideoUrl

  const watchLocal = () => navigate(`/watch/${id}`)
  const watchTrailer = () => navigate(`/watch/${id}?mode=trailer`)

  const genres = video.genre
    ? video.genre.split(',').map(g => g.trim()).filter(Boolean)
    : []

  return (
    <div>
      {/* Bildir Dialog */}
      {reportDialog.open && (
        <div onClick={closeReport} style={{ position: 'fixed', inset: 0, background: 'rgba(0,0,0,.82)', backdropFilter: 'blur(2px)', zIndex: 1000, display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem' }}>
          <div onClick={e => e.stopPropagation()} style={{ background: 'var(--ct-bg-card)', border: '1px solid var(--ct-border)', borderRadius: '14px', padding: '2rem', maxWidth: 460, width: '100%' }}>
            <h3 style={{ fontWeight: 800, marginBottom: '.5rem', display: 'flex', alignItems: 'center', gap: '.5rem' }}>
              <FiFlag style={{ color: 'var(--ct-danger)' }} /> Bildir
            </h3>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', marginBottom: '1rem' }}>
              <strong>"{reportDialog.targetLabel}"</strong> ile ilgili sorun/şikayetinizi açıklayın:
            </p>
            <textarea className="ct-input" rows={4} style={{ width: '100%', resize: 'vertical' }}
              placeholder="En az 10 karakter yazın..." value={reportMsg}
              onChange={e => setReportMsg(e.target.value)} autoFocus />
            <div style={{ display: 'flex', gap: '.75rem', justifyContent: 'flex-end', marginTop: '1rem' }}>
              <button className="btn-ghost-ct" onClick={closeReport}>İptal</button>
              <button className="btn-danger-ct" onClick={handleReport} disabled={reportLoading || reportMsg.trim().length < 10}>
                <FiFlag /> {reportLoading ? 'Gönderiliyor…' : 'Bildir'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Backdrop Hero */}
      <div style={{ position: 'relative', height: '60vh', minHeight: 400, overflow: 'hidden' }}>
        <img
          src={backdrop} alt={video.title}
          style={{ width: '100%', height: '100%', objectFit: 'cover' }}
          onError={e => { e.target.src = PLACEHOLDER_BACKDROP }}
        />
        <div style={{ position: 'absolute', inset: 0, background: 'linear-gradient(to right, rgba(14,14,26,.98) 0%, rgba(14,14,26,.6) 60%, transparent 100%), linear-gradient(to top, rgba(14,14,26,.98) 0%, transparent 50%)' }} />

        {/* Big play button overlay on backdrop */}
        {(hasLocalVideo || hasTrailer) && (
          <button
            onClick={hasLocalVideo ? watchLocal : watchTrailer}
            style={{
              position: 'absolute', top: '50%', left: '50%', transform: 'translate(-50%, -50%)',
              background: 'rgba(121,40,202,.75)', border: '3px solid rgba(255,255,255,.4)',
              borderRadius: '50%', width: 72, height: 72, cursor: 'pointer',
              display: 'flex', alignItems: 'center', justifyContent: 'center',
              color: '#fff', transition: 'all .2s', backdropFilter: 'blur(4px)',
              zIndex: 3,
            }}
            onMouseEnter={e => { e.currentTarget.style.background = 'rgba(121,40,202,.95)'; e.currentTarget.style.transform = 'translate(-50%, -50%) scale(1.08)' }}
            onMouseLeave={e => { e.currentTarget.style.background = 'rgba(121,40,202,.75)'; e.currentTarget.style.transform = 'translate(-50%, -50%) scale(1)' }}
            title={hasLocalVideo ? 'Filmi İzle' : 'Fragmanı İzle'}
          >
            <FiPlay size={28} style={{ marginLeft: 4 }} />
          </button>
        )}
      </div>

      <div style={{ maxWidth: 1200, margin: '-200px auto 0', padding: '0 2rem', position: 'relative', zIndex: 2 }}>
        <div style={{ display: 'flex', gap: '2rem', alignItems: 'flex-start', flexWrap: 'wrap' }}>

          {/* Poster with play overlay */}
          <div style={{ flexShrink: 0, position: 'relative', display: 'inline-block' }}>
            <img
              src={video.posterUrl || PLACEHOLDER_POSTER}
              alt={video.title}
              style={{ width: 200, borderRadius: 'var(--ct-radius)', border: '3px solid var(--ct-border)', boxShadow: 'var(--ct-shadow)', display: 'block' }}
              onError={e => { e.target.src = PLACEHOLDER_POSTER }}
            />
            {hasLocalVideo && (
              <button
                onClick={watchLocal}
                style={{
                  position: 'absolute', inset: 0, width: '100%', height: '100%',
                  background: 'rgba(0,0,0,0)', border: 'none', cursor: 'pointer',
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                  borderRadius: 'var(--ct-radius)', transition: 'background .2s',
                }}
                onMouseEnter={e => { e.currentTarget.style.background = 'rgba(0,0,0,.55)'; e.currentTarget.querySelector('span').style.opacity = '1' }}
                onMouseLeave={e => { e.currentTarget.style.background = 'rgba(0,0,0,0)'; e.currentTarget.querySelector('span').style.opacity = '0' }}
                title="Filmi İzle"
              >
                <span style={{
                  opacity: 0, transition: 'opacity .2s',
                  background: 'rgba(16,185,129,.9)',
                  borderRadius: '50%',
                  width: 56, height: 56, display: 'flex', alignItems: 'center', justifyContent: 'center',
                  flexDirection: 'column', gap: 2,
                }}>
                  <FiPlay size={24} style={{ color: '#fff', marginLeft: 4 }} />
                  <span style={{ fontSize: '.55rem', color: '#fff', letterSpacing: '.02em' }}>Film</span>
                </span>
              </button>
            )}
          </div>

          {/* Info */}
          <div style={{ flex: 1, minWidth: 280 }}>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '.4rem', marginBottom: '.75rem' }}>
              {genres.length > 0
                ? genres.map(g => <AppBadge key={g} variant="purple">{g}</AppBadge>)
                : video.genre && <AppBadge variant="purple">{video.genre}</AppBadge>
              }
              {video.releaseDate && <AppBadge variant="gray">{formatYear(video.releaseDate)}</AppBadge>}
              {extras?.certification && <AppBadge variant="yellow">{extras.certification}</AppBadge>}
            </div>

            <h1 style={{ fontSize: 'clamp(1.5rem, 3vw, 2.5rem)', fontWeight: 900, marginBottom: '.75rem' }}>
              {video.title}
              {(extras?.localTitle || extras?.originalTitle) && (
                <span style={{ display: 'block', fontSize: '1rem', fontWeight: 500, color: 'var(--ct-text-muted)', marginTop: '.3rem' }}>
                  {[extras.localTitle, extras.originalTitle].filter(Boolean).join(' · ')}
                </span>
              )}
            </h1>
            <p style={{ color: 'var(--ct-text-muted)', lineHeight: 1.7, marginBottom: '1.25rem', maxWidth: 600 }}>{video.description}</p>
            {extras?.directors?.length > 0 && (
              <p style={{ marginBottom: '1.25rem', fontSize: '.92rem' }}>
                <span style={{ color: 'var(--ct-text-muted)' }}>Yönetmen: </span><strong>{extras.directors.join(', ')}</strong>
              </p>
            )}

            {/* Stats */}
            <div style={{ display: 'flex', gap: '1.5rem', marginBottom: '1.5rem', flexWrap: 'wrap' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '.4rem', color: 'var(--ct-accent)' }}>
                <FiHeart /> <span style={{ fontWeight: 700 }}>{stats?.likeCount ?? 0}</span> Beğeni
              </div>
              {video.rating != null && (
                <div style={{ display: 'flex', alignItems: 'center', gap: '.4rem', color: '#f5c518' }}>
                  <FiStar />
                  <span style={{ fontWeight: 700 }}>{formatRating(video.rating)}</span>
                  <span style={{ fontSize: '.72rem', color: '#000', background: '#f5c518', padding: '.05rem .35rem', borderRadius: 4, fontWeight: 700 }}>IMDb</span>
                </div>
              )}
              <div style={{ display: 'flex', alignItems: 'center', gap: '.4rem', color: 'var(--ct-warning)' }}>
                <FiStar /> <span style={{ fontWeight: 700 }}>{stats?.avgRating ? formatRating(stats.avgRating) : '—'}</span>
                <span style={{ color: 'var(--ct-text-muted)', fontSize: '.85rem' }}>Kullanıcı ({stats?.ratingCount ?? 0} oy)</span>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: '.4rem', color: 'var(--ct-info)' }}>
                <FiMessageSquare /> <span style={{ fontWeight: 700 }}>{stats?.commentCount ?? 0}</span> Yorum
              </div>
            </div>

            {/* Progress */}
            {progress && (
              <div style={{ marginBottom: '1.25rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '.3rem', fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>
                  <span style={{ display: 'flex', alignItems: 'center', gap: '.4rem' }}>
                    Kaldığın yer
                    {formatPositionLabel(progress.positionSeconds) && (
                      <span style={{
                        background: 'var(--ct-primary-light)', color: 'var(--ct-secondary)',
                        borderRadius: 6, padding: '.1rem .45rem', fontSize: '.78rem', fontWeight: 700,
                      }}>
                        {formatPositionLabel(progress.positionSeconds)}
                      </span>
                    )}
                  </span>
                  <span style={{ fontWeight: 700 }}>
                    %{formatProgressPercent(progress.positionSeconds, progress.durationSeconds)}
                  </span>
                </div>
                <div className="ct-progress">
                  <div className="ct-progress-bar" style={{ width: `${formatProgressPercent(progress.positionSeconds, progress.durationSeconds)}%` }} />
                </div>
                {progress.durationSeconds && (
                  <div style={{ fontSize: '.75rem', color: 'var(--ct-text-dim)', marginTop: '.25rem', textAlign: 'right' }}>
                    Toplam: {formatPositionLabel(progress.durationSeconds)}
                  </div>
                )}
              </div>
            )}

            {/* Actions */}
            <div style={{ display: 'flex', gap: '.75rem', flexWrap: 'wrap', marginBottom: '1.5rem' }}>
              {/* Local MP4 play button */}
              {hasLocalVideo && (
                <button
                  className="btn-primary-ct"
                  onClick={watchLocal}
                  style={{ padding: '.55rem 1.25rem', background: 'linear-gradient(135deg, #10b981, #059669)' }}
                >
                  <FiPlay /> {resumePosition(progress) ? 'Devam Et' : 'Filmi İzle'}
                </button>
              )}
              {/* Trailer button */}
              {hasTrailer && (
                <button
                  className={hasLocalVideo ? 'btn-outline-ct' : 'btn-primary-ct'}
                  onClick={watchTrailer}
                  style={{ padding: '.55rem 1.25rem' }}
                >
                  <FiPlay /> Fragmanı İzle
                </button>
              )}

              {isAuthenticated ? (
                <>
                  <button className={liked ? 'btn-danger-ct' : 'btn-outline-ct'} onClick={handleLike}
                    style={{ padding: '.55rem 1.1rem', opacity: !liked && interactLocked ? .55 : 1 }}
                    title={!liked && interactLocked ? lockText('Beğenmek') : undefined}>
                    {!liked && interactLocked ? <FiLock /> : <FiHeart />} {liked ? 'Beğenildi' : 'Beğen'}
                  </button>
                  <button className={inWatchlist ? 'btn-primary-ct' : 'btn-outline-ct'} onClick={handleWatchlist} style={{ padding: '.55rem 1.1rem' }}>
                    {inWatchlist ? <FiCheck /> : <FiBookmark />} {inWatchlist ? 'Listede' : 'Listeye Ekle'}
                  </button>
                  <button className={inMustWatch ? 'btn-primary-ct' : 'btn-outline-ct'} onClick={handleMustWatch}
                    style={{ padding: '.55rem 1.1rem', opacity: !inMustWatch && mustWatchLocked ? .55 : 1 }}
                    title={!inMustWatch && mustWatchLocked ? mustWatchLockText() : undefined}>
                    {!inMustWatch && mustWatchLocked ? <FiLock /> : <FiEye />} {inMustWatch ? 'Mutlaka İzle ✓' : 'Mutlaka İzle'}
                  </button>
                  <button className="btn-outline-ct" onClick={() => openReport('VIDEO', Number(id), video.title)} style={{ padding: '.55rem 1rem', color: 'var(--ct-danger)', borderColor: 'var(--ct-danger)' }}>
                    <FiFlag /> Bildir
                  </button>
                  {isAdmin && (
                    <button className="btn-outline-ct" onClick={() => navigate(`/admin/videos/${id}/edit`)} style={{ padding: '.55rem 1.1rem' }}>
                      <FiEdit2 /> Düzenle
                    </button>
                  )}
                </>
              ) : (
                <button className="btn-outline-ct" onClick={() => navigate('/login', { state: { from: location } })}>
                  Giriş yaparak beğen ve listele
                </button>
              )}
              <button className="btn-outline-ct" onClick={handleShare} style={{ padding: '.55rem 1.1rem' }}>
                <FiShare2 /> Paylaş
              </button>
            </div>

          </div>
        </div>

        {/* Rating */}
        {isAuthenticated && (
          <div className="ct-card" style={{ padding: '1.5rem', marginTop: '2rem' }}>
            <h3 className="ct-section-title" style={{ marginBottom: '1rem' }}>Puanla</h3>
            <p style={{ color: 'var(--ct-text-muted)', fontSize: '.88rem', marginBottom: '.75rem' }}>
              {interactLocked
                ? <><FiLock /> {lockText('Puanlamak')}</>
                : myRating ? `Mevcut puanın: ${myRating}/10` : 'Bu içeriği henüz puanlamadın'}
            </p>
            <div style={{ opacity: interactLocked ? .45 : 1 }}>
              <StarRating value={myRating || 0} max={10} onChange={handleRate} readOnly={interactLocked} />
            </div>
          </div>
        )}

        {/* Comments */}
        <div className="ct-card" style={{ padding: '1.5rem', marginTop: '1.5rem' }}>
          <h3 className="ct-section-title" style={{ marginBottom: '1.25rem' }}>Son Yorumlar</h3>
          {isAuthenticated && banned && (
            <div className="ct-alert ct-alert-error" style={{ display: 'flex', alignItems: 'center', gap: '.6rem', marginBottom: '1.5rem', fontSize: '.88rem' }}>
              <FiLock style={{ flexShrink: 0 }} /> <span>{restrictionText(banned, 'yorum yapamazsın')}</span>
            </div>
          )}
          {isAuthenticated && !banned && (interactLocked || commentQuotaFull ? (
            <div style={{ display: 'flex', alignItems: 'center', gap: '.6rem', marginBottom: '1.5rem', padding: '.75rem 1rem', border: '1px dashed var(--ct-border)', borderRadius: 10, color: 'var(--ct-text-muted)', fontSize: '.88rem' }}>
              <FiLock style={{ flexShrink: 0 }} />
              <span>
                {interactLocked
                  ? (hasLocalVideo
                      ? `Yorum yazmak için filmi en az ${fmtMin(gate.interactRequiredSeconds)} izlemelisin. Kalan: ${fmtMin(interactLeft)}.`
                      : 'Bu film platformda izlenemediği için yorum yapılamaz.')
                  : `Bu filme ${gate.maxComments} yorum hakkını kullandın. Yorumlara yanıt vermeye devam edebilirsin.`}
              </span>
            </div>
          ) : (
            <form onSubmit={handleComment} style={{ display: 'flex', gap: '.75rem', marginBottom: '1.5rem' }}>
              <input
                className="ct-input"
                placeholder={gate ? `Yorumunuzu yazın… (${gate.myCommentCount + 1}/${gate.maxComments})` : 'Yorumunuzu yazın…'}
                value={comment}
                onChange={e => setComment(e.target.value)}
                maxLength={1000}
              />
              <button type="submit" className="btn-primary-ct" disabled={submitting || !comment.trim()}>
                <FiSend /> Gönder
              </button>
            </form>
          ))}
          {comments.length === 0 ? (
            <div className="empty-state" style={{ padding: '2rem' }}>
              <div className="empty-state-icon"><FiMessageSquare /></div>
              <h3>Henüz yorum yok</h3>
              <p>İlk yorumu siz yapın!</p>
            </div>
          ) : (
            <>
              {comments.map(c => {
                const likeState = commentLikes[c.id] || { liked: c.likedByMe || false, count: c.likeCount || 0 }
                const reply = replyStates[c.id] || { open: false, text: '', replies: [], loaded: false, submitting: false }
                return (
                  <div key={c.id} className="comment-item">
                    {/* Header */}
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span className="comment-user">
                        {c.userId ? (
                          <Link to={`/users/${c.userId}`} style={{ color: 'var(--ct-primary)', textDecoration: 'none', display: 'inline-flex', alignItems: 'center', gap: '.3rem' }} onClick={e => e.stopPropagation()}>
                            <FiUser size={13} /> {c.userDisplayName || 'Kullanıcı'}
                          </Link>
                        ) : (c.userDisplayName || 'Kullanıcı')}
                      </span>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '.5rem' }}>
                        <span className="comment-time">{formatTimeAgo(c.createdAt)}{c.isEdited && ' (düzenlendi)'}</span>
                        {isAdmin && typeof c.id === 'number' && (
                          <button className="btn-ghost-ct" title={c.spoiler ? 'Spoiler işaretini kaldır' : 'Spoiler olarak işaretle'}
                            style={{ padding: '.2rem .4rem', color: c.spoiler ? 'var(--ct-warning)' : 'var(--ct-text-dim)' }}
                            onClick={() => toggleSpoiler(c)}>
                            <FiEyeOff size={11} />
                          </button>
                        )}
                        {isAuthenticated && c.userId === user?.id ? (
                          <>
                            <button className="btn-ghost-ct" title="Düzenle" aria-label="Düzenle" style={{ padding: '.2rem .4rem', color: 'var(--ct-text-dim)' }}
                              onClick={() => setEditingId(c.id)}>
                              <FiEdit2 size={11} />
                            </button>
                            <button className="btn-ghost-ct" title="Sil" aria-label="Sil" style={{ padding: '.2rem .4rem', color: 'var(--ct-danger)' }}
                              onClick={() => setDeletingComment(c)}>
                              <FiTrash2 size={11} />
                            </button>
                          </>
                        ) : isAuthenticated && typeof c.id === 'number' && (
                          <button className="btn-ghost-ct" style={{ padding: '.2rem .4rem', color: 'var(--ct-text-dim)' }}
                            onClick={() => openReport('COMMENT', c.id, c.comment?.substring(0, 50))}>
                            <FiFlag size={11} />
                          </button>
                        )}
                      </div>
                    </div>

                  
                    {editingId === c.id ? (
                      <CommentEditor commentId={c.id} initialText={c.comment} onCancel={() => setEditingId(null)}
                        onSaved={saved => { patchComment(c.id, { comment: saved.comment, isEdited: true }); setEditingId(null) }} />
                    ) : (
                      <CommentBody c={c} revealed={revealed[c.id]} onReveal={() => reveal(c.id)} className="comment-text" />
                    )}

              
                    <div style={{ display: 'flex', alignItems: 'center', gap: '.75rem', marginTop: '.5rem' }}>
                   
                      <button
                        onClick={() => isAuthenticated ? handleCommentLike(c.id) : notify('Beğenmek için giriş yapın')}
                        style={{ background: 'none', border: 'none', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: '.3rem', color: likeState.liked ? 'var(--ct-accent)' : 'var(--ct-text-muted)', fontSize: '.82rem', padding: 0 }}
                      >
                        <FiHeart size={13} fill={likeState.liked ? 'currentColor' : 'none'} />
                        {likeState.count > 0 && likeState.count}
                      </button>
                      {/* Reply toggle */}
                      <button
                        onClick={() => toggleReplies(c.id)}
                        style={{ background: 'none', border: 'none', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: '.3rem', color: 'var(--ct-text-muted)', fontSize: '.82rem', padding: 0 }}
                      >
                        <FiMessageSquare size={13} />
                        {c.replyCount > 0 ? `${c.replyCount} Yanıt` : 'Yanıtla'}
                        {reply.open ? ' ▲' : ' ▼'}
                      </button>
                    </div>

                   
                    {reply.open && (
                      <div style={{ marginLeft: '1.5rem', marginTop: '.75rem', borderLeft: '2px solid var(--ct-border)', paddingLeft: '1rem' }}>
                        {/* Existing replies */}
                        {reply.replies.map(r => {
                          const rLike = commentLikes[r.id] || { liked: r.likedByMe || false, count: r.likeCount || 0 }
                          return (
                            <div key={r.id} style={{ marginBottom: '.75rem' }}>
                              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                                <span style={{ fontSize: '.82rem', fontWeight: 600, color: 'var(--ct-primary)' }}>
                                  {r.userId ? (
                                    <Link to={`/users/${r.userId}`} style={{ color: 'inherit', textDecoration: 'none' }}>
                                      <FiUser size={11} /> {r.userDisplayName || 'Kullanıcı'}
                                    </Link>
                                  ) : (r.userDisplayName || 'Kullanıcı')}
                                </span>
                                <span style={{ fontSize: '.75rem', color: 'var(--ct-text-muted)', display: 'inline-flex', alignItems: 'center', gap: '.35rem' }}>
                                  {formatTimeAgo(r.createdAt)}{r.isEdited && ' (düzenlendi)'}
                                  {isAdmin && typeof r.id === 'number' && (
                                    <button className="btn-ghost-ct" title={r.spoiler ? 'Spoiler işaretini kaldır' : 'Spoiler olarak işaretle'}
                                      style={{ padding: '.1rem .3rem', color: r.spoiler ? 'var(--ct-warning)' : 'var(--ct-text-dim)' }}
                                      onClick={() => toggleSpoiler(r)}>
                                      <FiEyeOff size={10} />
                                    </button>
                                  )}
                                  {isAuthenticated && r.userId === user?.id ? (
                          <>
                            <button className="btn-ghost-ct" title="Düzenle" aria-label="Düzenle" style={{ padding: '.2rem .4rem', color: 'var(--ct-text-dim)' }}
                              onClick={() => setEditingId(r.id)}>
                              <FiEdit2 size={10} />
                            </button>
                            <button className="btn-ghost-ct" title="Sil" aria-label="Sil" style={{ padding: '.2rem .4rem', color: 'var(--ct-danger)' }}
                              onClick={() => setDeletingComment(r)}>
                              <FiTrash2 size={10} />
                            </button>
                          </>
                        ) : isAuthenticated && typeof r.id === 'number' && (
                                    <button className="btn-ghost-ct" style={{ padding: '.1rem .3rem', color: 'var(--ct-text-dim)' }}
                                      onClick={() => openReport('COMMENT', r.id, r.comment?.substring(0, 50))}>
                                      <FiFlag size={10} />
                                    </button>
                                  )}
                                </span>
                              </div>
                              {editingId === r.id ? (
                                <CommentEditor commentId={r.id} initialText={r.comment} onCancel={() => setEditingId(null)}
                                  onSaved={saved => { patchComment(r.id, { comment: saved.comment, isEdited: true }); setEditingId(null) }} />
                              ) : (
                                <CommentBody c={r} revealed={revealed[r.id]} onReveal={() => reveal(r.id)}
                                  style={{ margin: '.3rem 0 .3rem', fontSize: '.88rem', color: 'var(--ct-text-muted)' }} />
                              )}
                              <button onClick={() => isAuthenticated ? handleCommentLike(r.id) : notify('Giriş yapın')}
                                style={{ background: 'none', border: 'none', cursor: 'pointer', display: 'inline-flex', alignItems: 'center', gap: '.3rem', color: rLike.liked ? 'var(--ct-accent)' : 'var(--ct-text-dim)', fontSize: '.78rem', padding: 0 }}>
                                <FiHeart size={11} fill={rLike.liked ? 'currentColor' : 'none'} />
                                {rLike.count > 0 && rLike.count}
                              </button>
                            </div>
                          )
                        })}
                        {!reply.loaded && <p style={{ fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>Yükleniyor…</p>}

                    
                        {isAuthenticated && banned && (
                          <p style={{ fontSize: '.8rem', color: 'var(--ct-danger)', marginTop: '.5rem' }}>
                            <FiLock size={11} /> {restrictionText(banned, 'yanıt yazamazsın')}
                          </p>
                        )}
                        {isAuthenticated && !banned && interactLocked && (
                          <p style={{ fontSize: '.8rem', color: 'var(--ct-text-dim)', marginTop: '.5rem' }}>
                            <FiLock size={11} /> Yanıt vermek için filmi en az {fmtMin(gate.interactRequiredSeconds)} izlemelisin.
                          </p>
                        )}
                        {isAuthenticated && !banned && !interactLocked && (
                          <div style={{ display: 'flex', gap: '.5rem', marginTop: '.5rem' }}>
                            <input className="ct-input" style={{ flex: 1, fontSize: '.88rem', padding: '.4rem .75rem' }}
                              placeholder="Yanıtınızı yazın…"
                              value={reply.text || ''}
                              onChange={e => setReplyStates(prev => ({ ...prev, [c.id]: { ...prev[c.id], text: e.target.value } }))}
                              onKeyDown={e => e.key === 'Enter' && !e.shiftKey && (e.preventDefault(), handleReply(c.id))}
                              maxLength={500}
                            />
                            <button className="btn-primary-ct" style={{ padding: '.4rem .75rem', fontSize: '.85rem' }}
                              onClick={() => handleReply(c.id)}
                              disabled={reply.submitting || !reply.text?.trim()}>
                              <FiSend size={13} />
                            </button>
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                )
              })}
              {commentMeta.page + 1 < commentMeta.totalPages && (
                <div style={{ textAlign: 'center', marginTop: '1rem' }}>
                  <button className="btn-ghost-ct" onClick={loadMoreComments} disabled={loadingMore}>
                    {loadingMore ? 'Yükleniyor…' : 'Daha Fazla Yorum Gör'}
                  </button>
                </div>
              )}
            </>
          )}
        </div>

   
        <MovieCast cast={extras?.cast} />

        {similar?.length > 0 && (
          <div style={{ marginTop: '2rem' }}>
            <h2 className="ct-section-title" style={{ marginBottom: '1rem' }}>Benzer İçerikler</h2>
            <VideoGrid videos={similar} minWidth={150} />
          </div>
        )}

        <div style={{ height: '3rem' }} />

        <ConfirmDialog open={!!deletingComment} title={deletingComment?.parentId ? 'Yanıtı Sil' : 'Yorumu Sil'} danger confirmLabel="Sil"
          message={deletingComment?.replyCount > 0
            ? `Yorumun ve altındaki ${deletingComment.replyCount} yanıt kalıcı olarak silinecek.`
            : `${deletingComment?.parentId ? 'Yanıtın' : 'Yorumun'} kalıcı olarak silinecek.`}
          onCancel={() => setDeletingComment(null)} onConfirm={handleDeleteComment} />
      </div>

    </div>
  )
}
