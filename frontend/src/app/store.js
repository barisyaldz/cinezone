import { combineReducers, configureStore } from '@reduxjs/toolkit'
import authReducer from '../features/auth/authSlice'
import homeReducer from '../features/home/homeSlice'
import videosReducer from '../features/videos/videosSlice'
import meReducer from '../features/me/meSlice'
import messagesReducer from '../features/messages/messagesSlice'

const reducers = {
  auth: authReducer,
  home: homeReducer,
  videos: videosReducer,
  me: meReducer,
  messages: messagesReducer,
}

export const store = configureStore({ reducer: combineReducers(reducers) })

/** Sonradan indirilen bölümlerin (yönetim paneli) verisini store'a ekler. */
export function injectReducer(name, reducer) {
  if (reducers[name]) return
  reducers[name] = reducer
  store.replaceReducer(combineReducers(reducers))
}
