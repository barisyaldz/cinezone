import { createSlice, createAsyncThunk } from '@reduxjs/toolkit'
import * as videosApi from '../../api/videosApi'

export const fetchVideoFullDetail = createAsyncThunk('videos/fullDetail', async (id, { rejectWithValue }) => {
  try {
    const res = await videosApi.getVideoFullDetail(id)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Video yüklenemedi')
  }
})

export const fetchDiscover = createAsyncThunk('videos/discover', async (params, { rejectWithValue }) => {
  try {
    const res = await videosApi.discoverVideos(params)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

export const fetchSearch = createAsyncThunk('videos/search', async ({ query, page, size, sort }, { rejectWithValue }) => {
  try {
    const res = await videosApi.searchVideos(query, page, size, sort)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Arama başarısız')
  }
})

export const fetchTopRated = createAsyncThunk('videos/topRated', async ({ page, size }, { rejectWithValue }) => {
  try {
    const res = await videosApi.getTopRated(page, size)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

export const fetchNewReleases = createAsyncThunk('videos/newReleases', async ({ page, size }, { rejectWithValue }) => {
  try {
    const res = await videosApi.getNewReleases(page, size)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

export const fetchTrending = createAsyncThunk('videos/trending', async (limit, { rejectWithValue }) => {
  try {
    const res = await videosApi.getTrending(limit)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

export const fetchByGenre = createAsyncThunk('videos/byGenre', async ({ genre, page, size, sort }, { rejectWithValue }) => {
  try {
    const res = await videosApi.getByGenre(genre, page, size, sort)
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

export const fetchGenres = createAsyncThunk('videos/genres', async (_, { rejectWithValue }) => {
  try {
    const res = await videosApi.getGenres()
    return res.data
  } catch (err) {
    return rejectWithValue(err.response?.data?.message || 'Yüklenemedi')
  }
})

const videosSlice = createSlice({
  name: 'videos',
  initialState: {
    currentDetail: null,
    discoverPage: null,
    searchPage: null,
    topRatedPage: null,
    newReleasesPage: null,
    trendingList: [],
    genrePage: null,
    genres: [],
    loading: false,
    error: null,
  },
  reducers: {},
  extraReducers: (builder) => {
    const pending = (state) => { state.loading = true; state.error = null }
    const rejected = (state, action) => { state.loading = false; state.error = action.payload }
    builder
      .addCase(fetchVideoFullDetail.pending, pending)
      .addCase(fetchVideoFullDetail.fulfilled, (s, a) => { s.loading = false; s.currentDetail = a.payload })
      .addCase(fetchVideoFullDetail.rejected, rejected)

      .addCase(fetchDiscover.pending, pending)
      .addCase(fetchDiscover.fulfilled, (s, a) => { s.loading = false; s.discoverPage = a.payload })
      .addCase(fetchDiscover.rejected, rejected)

      .addCase(fetchSearch.pending, pending)
      .addCase(fetchSearch.fulfilled, (s, a) => { s.loading = false; s.searchPage = a.payload })
      .addCase(fetchSearch.rejected, rejected)

      .addCase(fetchTopRated.pending, pending)
      .addCase(fetchTopRated.fulfilled, (s, a) => { s.loading = false; s.topRatedPage = a.payload })
      .addCase(fetchTopRated.rejected, rejected)

      .addCase(fetchNewReleases.pending, pending)
      .addCase(fetchNewReleases.fulfilled, (s, a) => { s.loading = false; s.newReleasesPage = a.payload })
      .addCase(fetchNewReleases.rejected, rejected)

      .addCase(fetchTrending.pending, pending)
      .addCase(fetchTrending.fulfilled, (s, a) => { s.loading = false; s.trendingList = a.payload })
      .addCase(fetchTrending.rejected, rejected)

      .addCase(fetchByGenre.pending, pending)
      .addCase(fetchByGenre.fulfilled, (s, a) => { s.loading = false; s.genrePage = a.payload })
      .addCase(fetchByGenre.rejected, rejected)

      .addCase(fetchGenres.fulfilled, (s, a) => { s.genres = a.payload })
  },
})

export default videosSlice.reducer
