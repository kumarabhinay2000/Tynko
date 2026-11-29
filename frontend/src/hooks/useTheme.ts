import { useEffect, useState } from 'react'

export type ThemeMode = 'light' | 'dark'

export function useTheme(): {
  theme: ThemeMode
  toggleTheme: () => void
} {
  const [theme, setTheme] = useState<ThemeMode>(() => {
    if (typeof window !== 'undefined') {
      const stored = localStorage.getItem('linkvault_theme')
      if (stored === 'light' || stored === 'dark') {
        return stored
      }
      if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
        return 'light'
      }
    }
    return 'dark'
  })

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme)
    localStorage.setItem('linkvault_theme', theme)
  }, [theme])

  const toggleTheme = () => {
    setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))
  }

  return { theme, toggleTheme }
}
