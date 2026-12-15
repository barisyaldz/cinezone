import { useEffect, useState } from 'react'
import { useDispatch, useSelector } from 'react-redux'
import { fetchAdminUsers } from '../../features/admin/adminSlice'
import * as adminApi from '../../api/adminApi'
import AppPagination from '../../components/common/AppPagination'
import AppSpinner from '../../components/common/AppSpinner'
import AppBadge from '../../components/common/AppBadge'
import ConfirmDialog from '../../components/common/ConfirmDialog'
import { useDebounce } from '../../hooks/useDebounce'
import { formatDate } from '../../utils/formatters'
import { toastError } from '../../utils/toast'
import { FiSearch, FiShield, FiUser, FiToggleLeft, FiToggleRight, FiTrash2, FiAward, FiLock } from 'react-icons/fi'
import { useNavigate } from 'react-router-dom'
import UserAvatar from '../../components/common/UserAvatar'

function RoleBadge({ role }) {
  if (role === 'SUPERADMIN') return <AppBadge variant="yellow"><FiAward size={10} /> Site Yöneticisi</AppBadge>
  if (role === 'ADMIN')      return <AppBadge variant="purple"><FiShield size={10} /> Admin</AppBadge>
  return                            <AppBadge variant="gray"><FiUser size={10} /> Kullanıcı</AppBadge>
}

const EMPTY_DIALOG = { open: false, title: '', message: '', onConfirm: null, danger: false, confirmLabel: 'Onayla' }

export default function AdminUsersPage() {
  const dispatch  = useDispatch()
  const navigate  = useNavigate()
  const { usersPage, loading } = useSelector(s => s.admin)
  const { user: me } = useSelector(s => s.auth)
  const isSuperAdmin = me?.role === 'SUPERADMIN'

  const [query, setQuery]   = useState('')
  const [page, setPage]     = useState(0)
  const [dialog, setDialog] = useState(EMPTY_DIALOG)
  const debouncedQuery = useDebounce(query)

  const reload = () => dispatch(fetchAdminUsers({ query: debouncedQuery || undefined, page, size: 20 }))
  useEffect(() => { reload() }, [dispatch, debouncedQuery, page])

  const closeDialog = () => setDialog(EMPTY_DIALOG)
  const showConfirm = (title, message, onConfirm, danger = false, confirmLabel = 'Onayla') =>
    setDialog({ open: true, title, message, onConfirm, danger, confirmLabel })

  const ask = {
    toggleStatus: (u) => showConfirm(
      u.enabled ? 'Devre Dışı Bırak' : 'Hesabı Aktifleştir',
      u.enabled
        ? `"${u.email}" hesabı devre dışı bırakılacak. Kullanıcı giriş yapamayacak.`
        : `"${u.email}" hesabı yeniden aktifleştirilecek.`,
      async () => { closeDialog(); try { await adminApi.updateUserStatus(u.id, !u.enabled); reload() } catch (e) { toastError(e) } },
      u.enabled
    ),
    makeAdmin: (u) => showConfirm(
      'Admin Yap',
      `"${u.email}" kullanıcısı Admin rolüne atanacak. Admin paneline erişim yetkisi kazanacak.`,
      async () => { closeDialog(); try { await adminApi.updateUserRole(u.id, 'ADMIN'); reload() } catch (e) { toastError(e) } }
    ),
    demote: (u) => showConfirm(
      'Rolü Düşür',
      `"${u.email}" kullanıcısının Admin rolü kaldırılacak ve standart kullanıcıya dönecek.`,
      async () => { closeDialog(); try { await adminApi.updateUserRole(u.id, 'USER'); reload() } catch (e) { toastError(e) } },
      true, 'Rolü Düşür'
    ),
    makeSuperAdmin: (u) => showConfirm(
      'Site Yöneticisi Yap',
      `"${u.email}" kullanıcısı Site Yöneticisi yapılacak. Bu rol sınırsız yetki verir, dikkatli kullanın.`,
      async () => { closeDialog(); try { await adminApi.updateUserRole(u.id, 'SUPERADMIN'); reload() } catch (e) { toastError(e) } },
      false, 'Site Yöneticisi Yap'
    ),
    delete: (u) => showConfirm(
      'Kullanıcıyı Sil',
      `"${u.email}" hesabı ve tüm verileri (yorumlar, izleme geçmişi, favoriler) kalıcı olarak silinecek. Bu işlem geri alınamaz.`,
      async () => { closeDialog(); try { await adminApi.deleteUser(u.id); reload() } catch (e) { toastError(e) } },
      true, 'Kalıcı Olarak Sil'
    ),
  }

  return (
    <div>
      <ConfirmDialog {...dialog} onCancel={closeDialog} />

      <div className="page-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <h1>👥 Kullanıcı Yönetimi</h1>
          <p>{usersPage?.totalElements ?? 0} kullanıcı kayıtlı</p>
        </div>
      </div>

      <div className="ct-card" style={{ padding: '1.5rem' }}>
        <div className="search-bar" style={{ marginBottom: '1.25rem', maxWidth: 400 }}>
          <FiSearch className="search-bar-icon" />
          <input className="ct-input" placeholder="E-posta veya ad ile ara…" value={query}
            onChange={e => setQuery(e.target.value)} style={{ paddingLeft: '2.5rem' }} />
        </div>

        {loading ? <AppSpinner /> : (
          <div style={{ overflowX: 'auto' }}>
            <table className="ct-table">
              <thead>
                <tr>
                  <th>ID</th><th></th><th>E-posta</th><th>Görünen Ad</th><th>Rol</th>
                  <th>Durum</th><th>Kayıt Tarihi</th><th>İşlemler</th>
                </tr>
              </thead>
              <tbody>
                {usersPage?.content?.map(u => {
                  const isSuperTarget = u.role === 'SUPERADMIN'
                  const isAdminTarget = u.role === 'ADMIN'
                  const canAct = isSuperTarget ? false : (isAdminTarget ? isSuperAdmin : true)

                  return (
                    <tr key={u.id}>
                      <td style={{ color: 'var(--ct-text-muted)', fontSize: '.82rem' }}>#{u.id}</td>
                      <td style={{ width: 36, paddingRight: 0 }}>
                        <UserAvatar avatarUrl={u.avatarUrl} displayName={u.displayName || u.email} size={30} fontSize={12} />
                      </td>
                      <td onClick={() => navigate(`/admin/users/${u.id}`)}
                        style={{ color: 'var(--ct-secondary)', fontWeight: 600, cursor: 'pointer' }}>
                        {u.email}
                      </td>
                      <td>{u.displayName || '—'}</td>
                      <td><RoleBadge role={u.role} /></td>
                      <td>
                        {u.banned ? (
                          <AppBadge variant="red">Banlı</AppBadge>
                        ) : (
                          <AppBadge variant={u.enabled ? 'green' : 'red'}>
                            {u.enabled ? 'Aktif' : 'Devre Dışı'}
                          </AppBadge>
                        )}
                      </td>
                      <td style={{ fontSize: '.82rem', color: 'var(--ct-text-muted)' }}>{formatDate(u.createdAt)}</td>
                      <td>
                        {isSuperTarget ? (
                          <FiLock size={14} style={{ color: 'var(--ct-text-muted)' }} title="Korumalı hesap" />
                        ) : canAct ? (
                          <div style={{ display: 'flex', gap: '.25rem', alignItems: 'center' }}>
                            <button className="btn-ghost-ct" onClick={() => ask.toggleStatus(u)}
                              title={u.enabled ? 'Devre Dışı Bırak' : 'Aktifleştir'}>
                              {u.enabled
                                ? <FiToggleRight size={18} color="var(--ct-success)" />
                                : <FiToggleLeft size={18} color="var(--ct-danger)" />}
                            </button>
                            {u.role === 'USER' && isSuperAdmin && (
                              <button className="btn-ghost-ct" onClick={() => ask.makeAdmin(u)}
                                title="Admin Yap" style={{ color: '#a78bfa' }}>
                                <FiShield size={15} />
                              </button>
                            )}
                            {u.role === 'ADMIN' && isSuperAdmin && (
                              <button className="btn-ghost-ct" onClick={() => ask.demote(u)}
                                title="User'a Düşür" style={{ color: 'var(--ct-text-muted)' }}>
                                <FiUser size={15} />
                              </button>
                            )}
                            {isSuperAdmin && (
                              <button className="btn-ghost-ct" onClick={() => ask.makeSuperAdmin(u)}
                                title="Site Yöneticisi Yap" style={{ color: 'var(--ct-warning)' }}>
                                <FiAward size={15} />
                              </button>
                            )}
                            <button className="btn-ghost-ct" onClick={() => ask.delete(u)}
                              title="Kullanıcıyı Sil" style={{ color: 'var(--ct-danger)' }}>
                              <FiTrash2 size={15} />
                            </button>
                          </div>
                        ) : (
                          <FiLock size={14} style={{ color: 'var(--ct-text-muted)' }} title="Yetersiz yetki" />
                        )}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        <AppPagination page={page} totalPages={usersPage?.totalPages} onChange={setPage} />
      </div>
    </div>
  )
}
