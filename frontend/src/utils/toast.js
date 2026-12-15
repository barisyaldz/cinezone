/** Sayfanın neresinde olursa olsun görünen kısa bildirim. Ekrana components/common/Toasts basar. */
let listener = null
let nextId = 1

export const onToast = (fn) => {
  listener = fn
  return () => { if (listener === fn) listener = null }
}

export const toast = (text, type = 'success') => listener?.({ id: nextId++, text, type })
export const toastError = (err, fallback = 'İşlem başarısız') =>
  toast(typeof err === 'string' ? err : err?.response?.data?.message || fallback, 'error')
