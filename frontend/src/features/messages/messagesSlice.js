import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import * as messagesApi from '../../api/messagesApi'
import { logout } from '../auth/authSlice'

/** Sunucudaki MessageService.PAGE_SIZE ile aynı. */
const PAGE_SIZE = 50
const preview = (text) => (text.length > 60 ? `${text.slice(0, 60)}…` : text)
const errorText = (e) => e.response?.data?.message
  || (e.response ? 'Mesaj gönderilemedi.' : 'Bağlantı yok. Mesaj gönderilemedi.')

export const fetchConversations = createAsyncThunk('messages/conversations', async (_, { rejectWithValue }) => {
  try { return (await messagesApi.getConversations()).data } catch (e) { return rejectWithValue(e.response?.data?.message || 'Sohbetler yüklenemedi.') }
})

/** Sohbetin en yeni mesajları. Sunucu bu isteği "okundu" saydığı için yalnız sohbet ekrandayken çağrılır. */
export const fetchMessages = createAsyncThunk('messages/thread', async (userId, { rejectWithValue }) => {
  try { return (await messagesApi.getMessages(userId)).data } catch (e) { return rejectWithValue(e.response?.data?.message || 'Mesajlar yüklenemedi.') }
})

export const fetchOlderMessages = createAsyncThunk('messages/older', async (userId, { getState, rejectWithValue }) => {
  const first = getState().messages.threads[userId]?.messages[0]
  try { return (await messagesApi.getMessages(userId, first?.id)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
}, {
  condition: (userId, { getState }) => {
    const t = getState().messages.threads[userId]
    return !!t?.messages.length && t.hasMore && !t.loadingOlder
  },
})

export const deleteMessageThunk = createAsyncThunk('messages/delete', async ({ userId, messageId }, { rejectWithValue }) => {
  try { await messagesApi.deleteMessage(messageId); return { userId, messageId } } catch (e) { return rejectWithValue(e.response?.data?.message || 'Mesaj silinemedi.') }
})

export const fetchUnreadCount = createAsyncThunk('messages/unreadCount', async (_, { rejectWithValue }) => {
  try { return (await messagesApi.getUnreadCount()).data.count } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const blockUserThunk = createAsyncThunk('messages/block', async (userId, { rejectWithValue }) => {
  try { await messagesApi.blockUser(userId); return userId } catch (e) { return rejectWithValue(e.response?.data?.message || 'Engellenemedi.') }
})

export const unblockUserThunk = createAsyncThunk('messages/unblock', async (userId, { rejectWithValue }) => {
  try { await messagesApi.unblockUser(userId); return userId } catch (e) { return rejectWithValue(e.response?.data?.message || 'Engel kaldırılamadı.') }
})

const initialState = {
  conversations: [],
  conversationsLoaded: false,
  threads: {},          // userId → { messages (eskiden yeniye), hasMore, loaded, loadingOlder, error }
  outbox: [],           // henüz gönderilmemiş mesajlar: { id, userId, content, createdAt, status, error }
  drafts: {},           // userId → yarım kalan metin
  typing: {},           // userId → son "yazıyor" bilgisinin zamanı (ms)
  activeUserId: null,   // ekranda açık olan sohbet
  unreadCount: 0,
  error: null,
}

const threadOf = (s, userId) => {
  if (!s.threads[userId]) s.threads[userId] = { messages: [], hasMore: false, loaded: false, loadingOlder: false, error: null }
  return s.threads[userId]
}

/**
 * Yeni gelen sayfayı eldekilerle id'ye göre birleştirir. justSent: istek yoldayken gönderilmiş
 * olabilecek mesajlar; geç gelen eski bir yanıt onları silmesin.
 */
function mergeNewest(current, fetched) {
  if (!fetched.length) return current.filter(m => m.justSent)
  const firstId = fetched[0].id
  const lastId = fetched[fetched.length - 1].id
  const readIds = new Set(current.filter(m => m.isRead).map(m => m.id))
  return [
    ...(fetched.length === PAGE_SIZE ? current.filter(m => m.id < firstId) : []),
    ...fetched.map(m => (readIds.has(m.id) ? { ...m, isRead: true } : m)),
    ...current.filter(m => m.id > lastId && m.justSent),
  ]
}

const messagesSlice = createSlice({
  name: 'messages',
  initialState,
  reducers: {
    setActiveUser(s, a) { s.activeUserId = a.payload },
    setDraft(s, a) { s.drafts[a.payload.userId] = a.payload.text },
    clearError(s) { s.error = null },
    queued(s, a) { s.outbox.push({ ...a.payload, status: 'sending', error: null }) },
    requeued(s, a) {
      s.outbox.forEach(m => { if (m.userId === a.payload) { m.status = 'sending'; m.error = null } })
    },
    discarded(s, a) { s.outbox = s.outbox.filter(m => m.id !== a.payload) },
    sendFailed(s, a) {
      s.outbox.forEach(m => {
        if (m.userId === a.payload.userId) { m.status = 'failed'; m.error = a.payload.error }
      })
    },
    messageSent(s, a) {
      const { tempId, userId, message } = a.payload
      s.outbox = s.outbox.filter(m => m.id !== tempId)
      const t = threadOf(s, userId)
      if (!t.messages.some(m => m.id === message.id)) t.messages.push({ ...message, justSent: true })
      const conv = s.conversations.find(c => c.userId === userId)
      if (conv) {
        Object.assign(conv, {
          lastMessage: preview(message.content), lastMessageAt: message.createdAt,
          lastMessageOwn: true, lastMessageRead: false,
        })
        s.conversations = [conv, ...s.conversations.filter(c => c.userId !== userId)]
      }
    },
    /** Karşı taraf sohbeti açtı: gönderdiklerim okundu. */
    readByPartner(s, a) {
      s.threads[a.payload]?.messages.forEach(m => { if (m.isOwn) m.isRead = true })
      const conv = s.conversations.find(c => c.userId === a.payload)
      if (conv?.lastMessageOwn) conv.lastMessageRead = true
    },
    partnerTyping(s, a) { s.typing[a.payload.userId] = a.payload.at },
    partnerStoppedTyping(s, a) { delete s.typing[a.payload] },
  },
  extraReducers: (builder) => {
    builder
      .addCase(fetchConversations.fulfilled, (s, a) => { s.conversationsLoaded = true; s.conversations = a.payload })
      .addCase(fetchConversations.rejected, (s, a) => { s.conversationsLoaded = true; s.error = a.payload })

      .addCase(fetchMessages.fulfilled, (s, a) => {
        const t = threadOf(s, a.meta.arg)
        const merged = mergeNewest(t.messages, a.payload)
        // Daha eski sayfalar elde duruyorsa "devamı var mı" bilgisi onlarınkidir.
        if (!t.loaded || merged[0]?.id === a.payload[0]?.id) t.hasMore = a.payload.length === PAGE_SIZE
        t.messages = merged
        t.loaded = true
        t.error = null
        const conv = s.conversations.find(c => c.userId === a.meta.arg)
        if (conv) { s.unreadCount = Math.max(0, s.unreadCount - conv.unreadCount); conv.unreadCount = 0 }
      })
      .addCase(fetchMessages.rejected, (s, a) => {
        const t = threadOf(s, a.meta.arg)
        t.loaded = true
        t.error = a.payload
      })

      .addCase(fetchOlderMessages.pending, (s, a) => { threadOf(s, a.meta.arg).loadingOlder = true })
      .addCase(fetchOlderMessages.fulfilled, (s, a) => {
        const t = threadOf(s, a.meta.arg)
        const known = new Set(t.messages.map(m => m.id))
        t.messages = [...a.payload.filter(m => !known.has(m.id)), ...t.messages]
        t.hasMore = a.payload.length === PAGE_SIZE
        t.loadingOlder = false
      })
      .addCase(fetchOlderMessages.rejected, (s, a) => { threadOf(s, a.meta.arg).loadingOlder = false })

      .addCase(deleteMessageThunk.fulfilled, (s, a) => {
        const t = threadOf(s, a.payload.userId)
        t.messages = t.messages.filter(m => m.id !== a.payload.messageId)
      })
      .addCase(deleteMessageThunk.rejected, (s, a) => { s.error = a.payload })

      .addCase(fetchUnreadCount.fulfilled, (s, a) => { s.unreadCount = a.payload })

      .addCase(blockUserThunk.fulfilled, (s, a) => {
        const conv = s.conversations.find(c => c.userId === a.payload)
        if (conv) conv.blocked = true
      })
      .addCase(blockUserThunk.rejected, (s, a) => { s.error = a.payload })
      .addCase(unblockUserThunk.fulfilled, (s, a) => {
        const conv = s.conversations.find(c => c.userId === a.payload)
        if (conv) conv.blocked = false
      })
      .addCase(unblockUserThunk.rejected, (s, a) => { s.error = a.payload })

      // Aynı tarayıcıda başka hesapla girilirse öncekinin sohbetleri görünmesin.
      .addCase(logout, () => initialState)
  },
})

export const {
  setActiveUser, setDraft, clearError, discarded, readByPartner, partnerTyping, partnerStoppedTyping,
} = messagesSlice.actions
const { queued, requeued, sendFailed, messageSent } = messagesSlice.actions

const wait = (ms) => new Promise(resolve => setTimeout(resolve, ms))
const sendingTo = new Set()
let tempCounter = 0

/**
 * Bekleyen mesajları yazıldıkları sırayla tek tek gönderir. Sunucunun hız sınırına (429)
 * takılan mesaj kaybolmaz, süre dolunca kendiliğinden gider.
 */
const flushOutbox = (userId) => async (dispatch, getState) => {
  if (sendingTo.has(userId)) return
  sendingTo.add(userId)
  const token = getState().auth.token
  const next = () => getState().messages.outbox.find(m => m.userId === userId && m.status === 'sending')
  try {
    for (let item = next(); item; item = next()) {
      try {
        const { data } = await messagesApi.sendMessage(userId, item.content)
        if (getState().auth.token !== token) return // bu arada oturum değişti
        dispatch(messageSent({ tempId: item.id, userId, message: data }))
      } catch (e) {
        if (e.response?.status === 429) {
          await wait((e.response.data?.details?.retryAfterSeconds || 2) * 1000)
        } else {
          // Sıra bozulmasın: arkadan gelenler de bekletilir, kullanıcı yeniden dener.
          dispatch(sendFailed({ userId, error: errorText(e) }))
        }
        if (getState().auth.token !== token) return
      }
    }
  } finally {
    sendingTo.delete(userId)
  }
}

export const sendMessage = (userId, content) => (dispatch) => {
  dispatch(queued({ id: `t${Date.now()}-${++tempCounter}`, userId, content, createdAt: new Date().toISOString() }))
  return dispatch(flushOutbox(userId))
}

export const retryFailed = (userId) => (dispatch) => {
  dispatch(requeued(userId))
  return dispatch(flushOutbox(userId))
}

export default messagesSlice.reducer
