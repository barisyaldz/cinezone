import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import * as meApi from '../../api/meApi'

export const fetchProfile = createAsyncThunk('me/profile', async (_, { rejectWithValue }) => {
  try { return (await meApi.getMe()).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const updateProfile = createAsyncThunk('me/update', async (data, { rejectWithValue }) => {
  try { return (await meApi.updateMe(data)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchLibrary = createAsyncThunk('me/library', async (_, { rejectWithValue }) => {
  try { return (await meApi.getLibrary()).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchVideoState = createAsyncThunk('me/videoState', async (videoId, { rejectWithValue }) => {
  try { return { videoId, ...(await meApi.getVideoState(videoId)).data } } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchWatchHistory = createAsyncThunk('me/watchHistory', async ({ page, size }, { rejectWithValue }) => {
  try { return (await meApi.getWatchHistory(page, size)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchContinueWatching = createAsyncThunk('me/continueWatching', async (_, { rejectWithValue }) => {
  try { return (await meApi.getContinueWatching()).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

const meSlice = createSlice({
  name: 'me',
  initialState: {
    profile: null,
    library: null,
    videoStates: {},
    watchHistory: null,
    continueWatching: [],
    loading: false,
    error: null,
  },
  reducers: {},
  extraReducers: (builder) => {
    const pending = (s) => { s.loading = true; s.error = null }
    const rejected = (s, a) => { s.loading = false; s.error = a.payload }
    builder
      .addCase(fetchProfile.pending, pending)
      .addCase(fetchProfile.fulfilled, (s, a) => { s.loading = false; s.profile = a.payload })
      .addCase(fetchProfile.rejected, rejected)

      .addCase(updateProfile.fulfilled, (s, a) => { s.profile = a.payload })

      .addCase(fetchLibrary.pending, pending)
      .addCase(fetchLibrary.fulfilled, (s, a) => { s.loading = false; s.library = a.payload })
      .addCase(fetchLibrary.rejected, rejected)

      .addCase(fetchVideoState.fulfilled, (s, a) => {
        const { videoId, ...rest } = a.payload
        s.videoStates[videoId] = rest
      })

      .addCase(fetchWatchHistory.pending, pending)
      .addCase(fetchWatchHistory.fulfilled, (s, a) => { s.loading = false; s.watchHistory = a.payload })
      .addCase(fetchWatchHistory.rejected, rejected)

      .addCase(fetchContinueWatching.fulfilled, (s, a) => { s.continueWatching = a.payload })
  },
})

export default meSlice.reducer
