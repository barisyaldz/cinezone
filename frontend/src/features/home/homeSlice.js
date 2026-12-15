import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import { getHomeRows } from '../../api/videosApi'

export const fetchHomeRows = createAsyncThunk('home/fetchRows', async (_, { rejectWithValue }) => {
  try {
    const res = await getHomeRows()
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

const homeSlice = createSlice({
  name: 'home',
  initialState: {
    hero: null,
    rows: [],
    loading: false,
    error: null,
  },
  reducers: {},
  extraReducers: (builder) => {
    builder
      .addCase(fetchHomeRows.pending, (state) => { state.loading = true; state.error = null })
      .addCase(fetchHomeRows.fulfilled, (state, action) => {
        state.loading = false
        state.hero = action.payload.hero
        state.rows = action.payload.rows
      })
      .addCase(fetchHomeRows.rejected, (state, action) => {
        state.loading = false
        state.error = action.payload
      })
  },
})

export default homeSlice.reducer
