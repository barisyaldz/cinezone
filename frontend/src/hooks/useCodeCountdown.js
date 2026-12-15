import { useEffect, useState } from 'react'

/** 6 haneli kodun ömrü. Backend'deki CODE_TTL ile aynı olmak zorunda (UserService.CODE_TTL). */
export const CODE_TTL_SECONDS = 180

const remainingFor = (sentAt) => {
  if (!sentAt) return 0
  return Math.max(0, CODE_TTL_SECONDS - Math.floor((Date.now() - sentAt) / 1000))
}

export function useCodeCountdown(sentAt) {
  const [secondsLeft, setSecondsLeft] = useState(() => remainingFor(sentAt))

  useEffect(() => {
    setSecondsLeft(remainingFor(sentAt))
    if (!sentAt) return

    const id = setInterval(() => {
      const left = remainingFor(sentAt)
      setSecondsLeft(left)
      if (left === 0) clearInterval(id)
    }, 1000)

    return () => clearInterval(id)
  }, [sentAt])

  return secondsLeft
}

/** 154 -> "2:34" */
export const formatCountdown = (seconds) =>
  `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
