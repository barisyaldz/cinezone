import { useEffect } from 'react'
import { useLocation, useNavigationType } from 'react-router-dom'
import { SITE_NAME } from '../../hooks/usePageTitle'
import { PAGE_PARAM } from '../../hooks/usePageParam'

const TITLES = {
  '/browse': 'Keşfet', '/search': 'Arama', '/trending': 'Trend', '/top-rated': 'En Çok Puan Alanlar',
  '/new-releases': 'Yeni Çıkanlar', '/profile': 'Profilim', '/library': 'Kütüphanem',
  '/watchlist': 'İzleme Listem', '/history': 'İzleme Geçmişim', '/continue-watching': 'Devam Et',
  '/my-comments': 'Yorumlarım', '/notifications': 'Bildirimler', '/messages': 'Mesajlar',
  '/support': 'Destek', '/quests': 'Görevler ve Unvanlar', '/login': 'Giriş Yap', '/register': 'Kayıt Ol',
  '/forgot-password': 'Şifremi Unuttum', '/admin': 'Yönetim Paneli',
}

function titleOf(pathname) {
  if (pathname.startsWith('/genre/')) {
    try { return decodeURIComponent(pathname.slice(7)) } catch { return null }
  }
  return TITLES[pathname] || TITLES[`/${pathname.split('/')[1]}`]
}

/**
 * Sayfa değişince başlığı yazar ve yeni sayfayı en üstten açar. "Geri" tuşunda konuma dokunmaz:
 * tarayıcı kullanıcıyı bıraktığı yere döndürür. Film ve profil sayfaları başlığı kendileri yazar.
 */
export default function RouteEffects() {
  const { pathname, search } = useLocation()
  const navigationType = useNavigationType()
  const page = new URLSearchParams(search).get(PAGE_PARAM)

  useEffect(() => {
    const title = titleOf(pathname)
    document.title = title ? `${title} | ${SITE_NAME}` : `${SITE_NAME} | Film keşfet ve izle`
  }, [pathname])

  useEffect(() => {
    if (navigationType !== 'POP') window.scrollTo(0, 0)
  }, [pathname, page]) // eslint-disable-line react-hooks/exhaustive-deps

  return null
}
