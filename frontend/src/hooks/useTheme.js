import { useEffect, useState } from 'react'

/** Aydınlık/karanlık tema. Site ve admin paneli aynı tercihi paylaşır. */
export function useTheme() {
  const [theme, setTheme] = useState(() => localStorage.getItem('ct-theme') || 'dark')

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme)
    localStorage.setItem('ct-theme', theme)
  }, [theme])

  return { theme, toggleTheme: () => setTheme(t => (t === 'dark' ? 'light' : 'dark')) }
}
