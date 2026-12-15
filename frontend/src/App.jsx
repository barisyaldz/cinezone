import { Suspense } from 'react'
import { Routes, Route } from 'react-router-dom'

import PublicLayout from './layouts/PublicLayout'
import { PrivateRoute, AdminRoute, GuestRoute, SuperAdminRoute } from './utils/guards'
import { lazyPage } from './utils/lazyPage'
import AppSpinner from './components/common/AppSpinner'
import SupportWidget from './components/common/SupportWidget'
import LiveUpdates from './components/common/LiveUpdates'
import RouteEffects from './components/common/RouteEffects'
import Toasts from './components/common/Toasts'

import HomePage from './pages/public/HomePage'

/*
 * Her sayfa ancak açılınca indirilir. Yönetim paneli ayrı dosyalardadır ve AdminRoute'tan geçemeyen
 * kişinin tarayıcısı onları hiç istemez. Asıl koruma yine sunucudadır (SecurityConfig).
 */
const AuthLayout = lazyPage(() => import('./layouts/AuthLayout'))
const AdminLayout = lazyPage(() => import('./layouts/AdminLayout'))

const BrowsePage = lazyPage(() => import('./pages/public/BrowsePage'))
const SearchPage = lazyPage(() => import('./pages/public/SearchPage'))
const MovieDetailPage = lazyPage(() => import('./pages/public/MovieDetailPage'))
const TrendingPage = lazyPage(() => import('./pages/public/TrendingPage'))
const TopRatedPage = lazyPage(() => import('./pages/public/TopRatedPage'))
const NewReleasesPage = lazyPage(() => import('./pages/public/NewReleasesPage'))
const GenrePage = lazyPage(() => import('./pages/public/GenrePage'))
const UserProfilePage = lazyPage(() => import('./pages/public/UserProfilePage'))
const WatchPage = lazyPage(() => import('./pages/public/WatchPage'))
const LoginPage = lazyPage(() => import('./pages/auth/LoginPage'))
const RegisterPage = lazyPage(() => import('./pages/auth/RegisterPage'))
const ForgotPasswordPage = lazyPage(() => import('./pages/auth/ForgotPasswordPage'))
const ProfilePage = lazyPage(() => import('./pages/me/ProfilePage'))
const LibraryPage = lazyPage(() => import('./pages/me/LibraryPage'))
const WatchlistPage = lazyPage(() => import('./pages/me/WatchlistPage'))
const WatchHistoryPage = lazyPage(() => import('./pages/me/WatchHistoryPage'))
const ContinueWatchingPage = lazyPage(() => import('./pages/me/ContinueWatchingPage'))
const MyCommentsPage = lazyPage(() => import('./pages/me/MyCommentsPage'))
const AdminDashboardPage = lazyPage(() => import('./pages/admin/AdminDashboardPage'))
const AdminUsersPage = lazyPage(() => import('./pages/admin/AdminUsersPage'))
const AdminUserDetailPage = lazyPage(() => import('./pages/admin/AdminUserDetailPage'))
const AdminVideosPage = lazyPage(() => import('./pages/admin/AdminVideosPage'))
const AdminVideoFormPage = lazyPage(() => import('./pages/admin/AdminVideoFormPage'))
const AdminTmdbPage = lazyPage(() => import('./pages/admin/AdminTmdbPage'))
const AdminCommentsPage = lazyPage(() => import('./pages/admin/AdminCommentsPage'))
const AdminStatsPage = lazyPage(() => import('./pages/admin/AdminStatsPage'))
const AdminReportsPage = lazyPage(() => import('./pages/admin/AdminReportsPage'))
const AdminSanctionsPage = lazyPage(() => import('./pages/admin/AdminSanctionsPage'))
const NotificationsPage = lazyPage(() => import('./pages/me/NotificationsPage'))
const MessagesPage = lazyPage(() => import('./pages/me/MessagesPage'))
const SupportPage = lazyPage(() => import('./pages/me/SupportPage'))
const QuestsPage = lazyPage(() => import('./pages/me/QuestsPage'))
const AdminSupportPage = lazyPage(() => import('./pages/admin/AdminSupportPage'))
const AdminTagsPage = lazyPage(() => import('./pages/admin/AdminTagsPage'))
const AdminQuestsPage = lazyPage(() => import('./pages/admin/AdminQuestsPage'))
const AdminAuditPage = lazyPage(() => import('./pages/admin/AdminAuditPage'))
const NotFoundPage = lazyPage(() => import('./pages/public/NotFoundPage'))

export default function App() {
  return (
    <>
    <LiveUpdates />
    <RouteEffects />
    <SupportWidget />
    <Toasts />
    <Suspense fallback={<AppSpinner text="Yükleniyor…" />}>
    <Routes>
  
      <Route element={<PublicLayout />}>
        <Route path="/" element={<HomePage />} />
        <Route path="/browse" element={<BrowsePage />} />
        <Route path="/search" element={<SearchPage />} />
        <Route path="/movies/:id" element={<MovieDetailPage />} />
        <Route path="/trending" element={<TrendingPage />} />
        <Route path="/top-rated" element={<TopRatedPage />} />
        <Route path="/new-releases" element={<NewReleasesPage />} />
        <Route path="/genre/:genre" element={<GenrePage />} />
        <Route path="/users/:userId" element={<UserProfilePage />} />

       
        <Route path="/profile" element={<PrivateRoute><ProfilePage /></PrivateRoute>} />
        <Route path="/library" element={<PrivateRoute><LibraryPage /></PrivateRoute>} />
        <Route path="/watchlist" element={<PrivateRoute><WatchlistPage /></PrivateRoute>} />
        <Route path="/history" element={<PrivateRoute><WatchHistoryPage /></PrivateRoute>} />
        <Route path="/continue-watching" element={<PrivateRoute><ContinueWatchingPage /></PrivateRoute>} />
        <Route path="/my-comments" element={<PrivateRoute><MyCommentsPage /></PrivateRoute>} />
        <Route path="/notifications" element={<PrivateRoute><NotificationsPage /></PrivateRoute>} />
        <Route path="/messages" element={<PrivateRoute><MessagesPage /></PrivateRoute>} />
        <Route path="/messages/:userId" element={<PrivateRoute><MessagesPage /></PrivateRoute>} />
        <Route path="/support" element={<PrivateRoute><SupportPage /></PrivateRoute>} />
        <Route path="/support/:ticketId" element={<PrivateRoute><SupportPage /></PrivateRoute>} />
        <Route path="/quests" element={<PrivateRoute><QuestsPage /></PrivateRoute>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>

   
      <Route element={<AuthLayout />}>
        <Route path="/login" element={<GuestRoute><LoginPage /></GuestRoute>} />
        <Route path="/register" element={<GuestRoute><RegisterPage /></GuestRoute>} />
        <Route path="/forgot-password" element={<GuestRoute><ForgotPasswordPage /></GuestRoute>} />
      </Route>

     
      <Route path="/admin" element={<AdminRoute><AdminLayout /></AdminRoute>}>
        <Route index element={<AdminDashboardPage />} />
        <Route path="users" element={<AdminUsersPage />} />
        <Route path="users/:userId" element={<AdminUserDetailPage />} />
        <Route path="videos" element={<AdminVideosPage />} />
        <Route path="videos/new" element={<AdminVideoFormPage />} />
        <Route path="videos/:videoId/edit" element={<AdminVideoFormPage />} />
        <Route path="tmdb" element={<AdminTmdbPage />} />
        <Route path="comments" element={<AdminCommentsPage />} />
        <Route path="reports" element={<AdminReportsPage />} />
        <Route path="sanctions" element={<AdminSanctionsPage />} />
        <Route path="stats" element={<AdminStatsPage />} />
        <Route path="support" element={<AdminSupportPage />} />
        <Route path="support/:ticketId" element={<AdminSupportPage />} />
        <Route path="tags" element={<AdminTagsPage />} />
        <Route path="quests" element={<AdminQuestsPage />} />
        <Route path="audit" element={<SuperAdminRoute><AdminAuditPage /></SuperAdminRoute>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>

    
      <Route path="/watch/:id" element={<WatchPage />} />

    </Routes>
    </Suspense>
    </>
  )
}
