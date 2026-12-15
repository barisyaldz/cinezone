import { useEffect } from 'react'

export const SITE_NAME = 'CineZone'

/** Tarayıcı sekmesindeki başlık. Boşsa dokunmaz (veri yüklenirken önceki başlık kalır). */
export function usePageTitle(title) {
  useEffect(() => {
    if (title) document.title = `${title} | ${SITE_NAME}`
  }, [title])
}
