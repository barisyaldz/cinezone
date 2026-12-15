import { useEffect } from 'react'
import { useDispatch, useSelector, useStore } from 'react-redux'
import { API_BASE_URL } from '../../utils/constants'
import {
  fetchConversations, fetchMessages, fetchUnreadCount, partnerStoppedTyping, partnerTyping, readByPartner,
} from '../../features/messages/messagesSlice'

/** Bildirim sayacını gösteren bileşenler bu olayı dinler. */
export const NOTIFICATION_EVENT = 'ct:notification'

const HIDDEN_CLOSE_MS = 30_000
const FALLBACK_POLL_MS = 20_000
const MAX_RETRY_MS = 30_000

/** SSE akışını okur. EventSource başlık gönderemediği (token taşıyamadığı) için fetch kullanılır. */
async function readStream(token, signal, onEvent) {
  const res = await fetch(`${API_BASE_URL}/me/live`, {
    headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' }, signal,
  })
  if (!res.ok || !res.body) throw Object.assign(new Error(`HTTP ${res.status}`), { status: res.status })
  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) return
    buffer += value.replace(/\r/g, '')
    let end
    while ((end = buffer.indexOf('\n\n')) >= 0) {
      const lines = buffer.slice(0, end).split('\n')
      buffer = buffer.slice(end + 2)
      const name = lines.find(l => l.startsWith('event:'))?.slice(6).trim()
      const data = lines.filter(l => l.startsWith('data:')).map(l => l.slice(5)).join('\n')
      if (name) onEvent(name, data ? JSON.parse(data) : {})
    }
  }
}

/**
 * Sunucudan anlık haber alır: yeni mesaj, okundu, yazıyor, bildirim. Haberde içerik yoktur,
 * veri normal uçlardan çekilir. Bağlantı yoksa seyrek sorgulamaya düşer. Uzun süre arka planda
 * kalan sekme bağlantıyı bırakır (tarayıcı aynı siteye en fazla 6 bağlantı açar), dönünce tazeler.
 */
export default function LiveUpdates() {
  const token = useSelector(s => s.auth.token)
  const dispatch = useDispatch()
  const store = useStore()

  useEffect(() => {
    if (!token) return undefined
    let stopped = false
    let connected = false
    let controller = null
    let retryMs = 1000
    let retryTimer, hideTimer, listTimer

    const visible = () => document.visibilityState === 'visible'
    const refreshLists = () => {
      clearTimeout(listTimer)
      listTimer = setTimeout(() => {
        dispatch(fetchUnreadCount())
        if (store.getState().messages.conversationsLoaded) dispatch(fetchConversations())
      }, 200)
    }
    const refreshActiveThread = (userId) => {
      const { activeUserId } = store.getState().messages
      if (activeUserId && visible() && (userId == null || userId === activeUserId)) dispatch(fetchMessages(activeUserId))
    }
    const resync = () => {
      refreshActiveThread()
      refreshLists()
      window.dispatchEvent(new Event(NOTIFICATION_EVENT))
    }

    const onEvent = (name, { userId }) => {
      if (name === 'ready') { connected = true; retryMs = 1000; resync() }
      if (name === 'message') { dispatch(partnerStoppedTyping(userId)); refreshActiveThread(userId); refreshLists() }
      if (name === 'read') { dispatch(readByPartner(userId)); refreshActiveThread(userId) }
      if (name === 'typing') dispatch(partnerTyping({ userId, at: Date.now() }))
      if (name === 'notification') window.dispatchEvent(new Event(NOTIFICATION_EVENT))
    }

    const connect = () => {
      clearTimeout(retryTimer)
      if (stopped || controller) return
      const own = new AbortController()
      controller = own
      readStream(token, own.signal, onEvent)
        .catch(err => { if (err.status === 401) stopped = true }) // oturum bitti: girişe axios yönlendirir
        .finally(() => {
          if (controller !== own) return
          controller = null
          connected = false
          if (stopped) return
          retryTimer = setTimeout(connect, retryMs)
          retryMs = Math.min(retryMs * 2, MAX_RETRY_MS)
        })
    }
    const disconnect = () => {
      clearTimeout(retryTimer)
      const old = controller
      controller = null
      connected = false
      old?.abort()
    }

    const onVisibility = () => {
      clearTimeout(hideTimer)
      if (visible()) { retryMs = 1000; connect(); resync() }
      else hideTimer = setTimeout(disconnect, HIDDEN_CLOSE_MS)
    }
    const poll = setInterval(() => { if (!connected && visible()) resync() }, FALLBACK_POLL_MS)

    connect()
    document.addEventListener('visibilitychange', onVisibility)
    return () => {
      stopped = true
      disconnect()
      clearInterval(poll)
      clearTimeout(hideTimer)
      clearTimeout(listTimer)
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [token, dispatch, store])

  return null
}
