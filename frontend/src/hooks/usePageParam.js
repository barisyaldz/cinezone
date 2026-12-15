import { useCallback } from 'react'
import { useSearchParams } from 'react-router-dom'

export const PAGE_PARAM = 'sayfa'

/**
 * Sayfa numarası adres çubuğunda (?sayfa=3) durur: film açıp geri dönünce, yenileyince ya da
 * bağlantı paylaşınca aynı sayfa açılır. Kodda 0'dan, adreste 1'den başlar.
 */
export function usePageParam() {
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, (parseInt(params.get(PAGE_PARAM), 10) || 1) - 1)

  const setPage = useCallback((next, options) => {
    setParams(prev => {
      const p = new URLSearchParams(prev)
      if (next > 0) p.set(PAGE_PARAM, next + 1)
      else p.delete(PAGE_PARAM)
      return p
    }, options)
  }, [setParams])

  return [page, setPage]
}
