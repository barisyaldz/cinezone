import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import * as adminApi from '../../api/adminApi'

export const fetchStats = createAsyncThunk('admin/stats', async (_, { rejectWithValue }) => {
  try { return (await adminApi.getAdminStats()).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchAdminUsers = createAsyncThunk('admin/users', async ({ query, page, size }, { rejectWithValue }) => {
  try { return (await adminApi.getAdminUsers(query, page, size)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchAdminVideos = createAsyncThunk('admin/videos', async (params, { rejectWithValue }) => {
  try { return (await adminApi.getAdminVideos(params)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const fetchAdminComments = createAsyncThunk('admin/comments', async ({ page, size, query }, { rejectWithValue }) => {
  try { return (await adminApi.getAdminComments(page, size, query)).data } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const deleteCommentThunk = createAsyncThunk('admin/deleteComment', async (id, { rejectWithValue }) => {
  try { await adminApi.deleteComment(id); return id } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

export const deleteVideoThunk = createAsyncThunk('admin/deleteVideo', async (id, { rejectWithValue }) => {
  try { await adminApi.deleteVideo(id); return id } catch (e) { return rejectWithValue(e.response?.data?.message) }
})

const adminSlice = createSlice({
  name: 'admin',
  initialState: {
    stats: null,
    usersPage: null,
    videosPage: null,
    commentsPage: null,
    loading: false,
    error: null,
  },
  reducers: {},
  extraReducers: (builder) => {
    const pending = (s) => { s.loading = true; s.error = null }
    const rejected = (s, a) => { s.loading = false; s.error = a.payload }
    builder
      .addCase(fetchStats.pending, pending)
      .addCase(fetchStats.fulfilled, (s, a) => { s.loading = false; s.stats = a.payload })
      .addCase(fetchStats.rejected, rejected)

      .addCase(fetchAdminUsers.pending, pending)
      .addCase(fetchAdminUsers.fulfilled, (s, a) => { s.loading = false; s.usersPage = a.payload })
      .addCase(fetchAdminUsers.rejected, rejected)

      .addCase(fetchAdminVideos.pending, pending)
      .addCase(fetchAdminVideos.fulfilled, (s, a) => { s.loading = false; s.videosPage = a.payload })
      .addCase(fetchAdminVideos.rejected, rejected)

      .addCase(fetchAdminComments.pending, pending)
      .addCase(fetchAdminComments.fulfilled, (s, a) => { s.loading = false; s.commentsPage = a.payload })
      .addCase(fetchAdminComments.rejected, rejected)

      .addCase(deleteCommentThunk.fulfilled, (s, a) => {
        if (s.commentsPage?.content) {
          s.commentsPage.content = s.commentsPage.content.filter(c => c.id !== a.payload)
        }
      })
      .addCase(deleteVideoThunk.fulfilled, (s, a) => {
        if (s.videosPage?.content) {
          s.videosPage.content = s.videosPage.content.filter(v => v.id !== a.payload)
        }
      })
  },
})

export default adminSlice.reducer
