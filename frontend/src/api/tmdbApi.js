import api from './axiosInstance'

// Listeler TMDB'nin kendi yanıtıdır: { results: [{ id, title, release_date, poster_path, vote_average, … }], total_pages }
export const searchTmdb = (query, page) => api.get('/tmdb/search', { params: { query, page } })
export const getTmdbPopular = (page) => api.get('/tmdb/popular', { params: { page } })
export const getTmdbTopRated = (page) => api.get('/tmdb/top-rated', { params: { page } })
export const getTmdbByGenre = (genreId, page) => api.get('/tmdb/discover/genre', { params: { genreId, page } })
/** Katalogda zaten olanlar: { tmdbId: filmId }. */
export const getTmdbExisting = (ids) => api.get('/tmdb/existing', { params: { ids: ids.join(',') } })
export const importTmdbMovie = (movieId) => api.post('/tmdb/import', null, { params: { movieId } })
