import { lazy } from 'react'

const RELOAD_KEY = 'ct-chunk-reload'

/**
 * Sayfayı ancak açılınca indirir. Site güncellenince eski sekmedeki dosya adları sunucuda kalmaz;
 * o durumda sayfa bir kez yenilenir. Yine olmazsa hata ErrorBoundary'ye düşer (sonsuz yenileme olmaz).
 */
export function lazyPage(load) {
  return lazy(() => load().then((module) => {
    sessionStorage.removeItem(RELOAD_KEY)
    return module
  }, (err) => {
    if (sessionStorage.getItem(RELOAD_KEY)) throw err
    sessionStorage.setItem(RELOAD_KEY, '1')
    window.location.reload()
    return new Promise(() => {})
  }))
}
