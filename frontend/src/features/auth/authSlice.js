import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import * as authApi from '../../api/authApi'
import { TOKEN_KEY, USER_KEY } from '../../utils/constants'

/**
 * Sunucunun gönderdiği mesajı tercih eder. Mesaj yoksa genel bir metin yerine
 * NE olduğunu söyler: yanıt hiç gelmediyse bağlantı, geldiyse HTTP kodu.
 * "İşlem başarısız" gibi boş bir uyarı hata ayıklamayı imkânsız hale getiriyordu.
 */
const errorMessage = (err, fallback) => {
  const serverMessage = err.response?.data?.message
  if (serverMessage) return serverMessage
  if (!err.response) return 'Sunucuya ulaşılamadı. Bağlantınızı kontrol edin veya birazdan tekrar deneyin.'
  return `${fallback} (HTTP ${err.response.status})`
}

/**
 * 429 yanıtlarının makine okunur kısmı. retryAfterSeconds SUNUCUDAKİ gerçek
 * kalan süredir: sayaç bununla kurulunca farklı sekme/cihaz da aynı süreyi görür.
 */
const rateLimitInfo = (err) => ({
  code: err.response?.data?.error || null,
  retryAfterSeconds: Number(err.response?.data?.details?.retryAfterSeconds) || 0,
})

const storedToken = localStorage.getItem(TOKEN_KEY)
const storedUser = localStorage.getItem(USER_KEY)

export const loginThunk = createAsyncThunk('auth/login', async (credentials, { rejectWithValue }) => {
  try {
    const res = await authApi.login(credentials)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Giriş başarısız'))
  }
})

export const verifyLoginThunk = createAsyncThunk('auth/verifyLogin', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.verifyLogin(data)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Kod doğrulanamadı'))
  }
})

export const resendLoginCodeThunk = createAsyncThunk('auth/resendLoginCode', async (challengeToken, { rejectWithValue }) => {
  try {
    const res = await authApi.resendLoginCode(challengeToken)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Kod gönderilemedi'))
  }
})

/** Oturumu açar: token ve kullanıcı hem store'a hem tarayıcıya yazılır. */
const openSession = (state, data) => {
  state.loading = false
  state.twoFactor = null
  state.token = data.token
  state.user = {
    id: data.id,
    email: data.email,
    displayName: data.displayName,
    role: data.role,
    avatarUrl: data.avatarUrl || null,
  }
  localStorage.setItem(TOKEN_KEY, data.token)
  localStorage.setItem(USER_KEY, JSON.stringify(state.user))
}

/** Yönetici hesabında şifre yetmedi: kod ekranı bu bilgiyle açılır. Süreler bitiş anına çevrilir. */
const startTwoFactor = (state, twoFactor) => {
  state.loading = false
  state.twoFactor = {
    challengeToken: twoFactor.challengeToken,
    email: twoFactor.email,
    expiresAt: Date.now() + twoFactor.expiresInSeconds * 1000,
    resendAt: Date.now() + twoFactor.resendInSeconds * 1000,
  }
}

export const registerThunk = createAsyncThunk('auth/register', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.register(data)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Kayıt başarısız'))
  }
})

export const verifyEmailThunk = createAsyncThunk('auth/verifyEmail', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.verifyEmailCode(data)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Doğrulama başarısız'))
  }
})

export const resendVerificationThunk = createAsyncThunk('auth/resendVerification', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.resendVerification(data)
    return res.data
  } catch (err) {
    return rejectWithValue({ message: errorMessage(err, 'Kod gönderilemedi'), ...rateLimitInfo(err) })
  }
})

export const forgotPasswordThunk = createAsyncThunk('auth/forgotPassword', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.forgotPassword(data)
    return res.data
  } catch (err) {
    // 429 = bekleme süresi/kota. Bu bir hata değil, bilgi: kırmızı kutu yerine
    // bilgi kutusunda gösterilsin diye işaretliyoruz.
    return rejectWithValue({
      message: errorMessage(err, 'İşlem başarısız'),
      notice: err.response?.status === 429,
      ...rateLimitInfo(err),
    })
  }
})

export const verifyResetCodeThunk = createAsyncThunk('auth/verifyResetCode', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.verifyResetCode(data)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Geçersiz kod'))
  }
})

export const resetPasswordThunk = createAsyncThunk('auth/resetPassword', async (data, { rejectWithValue }) => {
  try {
    const res = await authApi.resetPassword(data)
    return res.data
  } catch (err) {
    return rejectWithValue(errorMessage(err, 'Şifre sıfırlama başarısız'))
  }
})

const authSlice = createSlice({
  name: 'auth',
  initialState: {
    token: storedToken || null,
    user: storedUser ? JSON.parse(storedUser) : null,
    loading: false,
    error: null,
    twoFactor: null,
    registerSuccess: false,
    verifySuccess: false,
    forgotSent: false,
    forgotNotice: null,
    resetToken: null,
    resetSuccess: false,
  },
  reducers: {
    logout(state) {
      state.token = null
      state.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
    /** Şifre değişince sunucu eski token'ları geçersiz kılar ve bu oturum için yenisini verir. */
    tokenRefreshed(state, action) {
      state.token = action.payload
      localStorage.setItem(TOKEN_KEY, action.payload)
    },
    cancelTwoFactor(state) {
      state.twoFactor = null
      state.error = null
    },
    clearError(state) {
      state.error = null
      state.twoFactor = null
      state.forgotNotice = null
      state.registerSuccess = false
      state.verifySuccess = false
      state.forgotSent = false
      state.resetToken = null
      state.resetSuccess = false
    },
  },
  extraReducers: (builder) => {
    builder
      // Login
      .addCase(loginThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(loginThunk.fulfilled, (state, action) => {
        if (action.payload.twoFactor) startTwoFactor(state, action.payload.twoFactor)
        else openSession(state, action.payload)
      })
      .addCase(loginThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      // Girişin ikinci adımı (yöneticiler)
      .addCase(verifyLoginThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(verifyLoginThunk.fulfilled, (state, action) => openSession(state, action.payload))
      .addCase(verifyLoginThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      .addCase(resendLoginCodeThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(resendLoginCodeThunk.fulfilled, (state, action) => startTwoFactor(state, action.payload.twoFactor || action.payload))
      .addCase(resendLoginCodeThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      // Register
      .addCase(registerThunk.pending, (state) => { state.loading = true; state.error = null; state.registerSuccess = false })
      .addCase(registerThunk.fulfilled, (state) => { state.loading = false; state.registerSuccess = true })
      .addCase(registerThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      // Verify email
      .addCase(verifyEmailThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(verifyEmailThunk.fulfilled, (state) => { state.loading = false; state.verifySuccess = true })
      .addCase(verifyEmailThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      // Forgot password
      .addCase(forgotPasswordThunk.pending, (state) => { state.loading = true; state.error = null; state.forgotNotice = null })
      .addCase(forgotPasswordThunk.fulfilled, (state) => { state.loading = false; state.forgotSent = true })
      .addCase(forgotPasswordThunk.rejected, (state, action) => {
        state.loading = false
        const { message, notice, code } = action.payload || {}
        if (notice) state.forgotNotice = message
        else state.error = message
        // Kod gerçekte gönderilmiş, sadece hâlâ geçerli: kullanıcıyı kod
        // ekranında tut, baştan e-posta yazdırma.
        if (code === 'CODE_ALREADY_SENT') state.forgotSent = true
      })
      // Doğrulama kodunu yeniden gönder
      .addCase(resendVerificationThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(resendVerificationThunk.fulfilled, (state) => { state.loading = false })
      .addCase(resendVerificationThunk.rejected, (state, action) => {
        state.loading = false
        state.error = action.payload?.message
      })
      // Verify reset code
      .addCase(verifyResetCodeThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(verifyResetCodeThunk.fulfilled, (state, action) => { state.loading = false; state.resetToken = action.payload.resetToken })
      .addCase(verifyResetCodeThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
      // Reset password
      .addCase(resetPasswordThunk.pending, (state) => { state.loading = true; state.error = null })
      .addCase(resetPasswordThunk.fulfilled, (state) => { state.loading = false; state.resetSuccess = true })
      .addCase(resetPasswordThunk.rejected, (state, action) => { state.loading = false; state.error = action.payload })
  },
})

export const { logout, clearError, cancelTwoFactor, tokenRefreshed } = authSlice.actions
export default authSlice.reducer
