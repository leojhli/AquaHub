import { StrictMode, useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link, Navigate, NavLink, Route, Routes, useNavigate, useParams } from 'react-router'
import { api, ApiError, type Me, messageOf, whenSignedOut } from './api'
import { GroupsPage } from './pages/GroupsPage'
import { HomePage } from './pages/HomePage'
import { ImportPage } from './pages/ImportPage'
import { PasswordPage } from './pages/PasswordPage'
import { PracticesPage } from './pages/PracticesPage'
import { SignInPage } from './pages/SignInPage'
import { SwimmerPage } from './pages/SwimmerPage'
import { SwimmersPage } from './pages/SwimmersPage'
import './style.css'
import { ErrorNote } from './ui'

function App() {
  // undefined while the first check is running, null when signed out
  const [me, setMe] = useState<Me | null>()
  const [error, setError] = useState('')
  const navigate = useNavigate()

  useEffect(() => {
    whenSignedOut(() => setMe(null))
    api<Me>('GET', '/auth/me').then(setMe, (e) =>
      e instanceof ApiError && e.status === 401 ? setMe(null) : setError(messageOf(e)),
    )
  }, [])

  async function signOut() {
    await api('POST', '/auth/logout')
    setMe(null)
    // The next person to sign in here may not be allowed on this page.
    navigate('/')
  }

  if (error) return <ErrorNote>{error}</ErrorNote>
  if (me === undefined) return null
  if (me === null) return <SignInPage onSignedIn={setMe} />
  if (me.mustChangePassword) return <PasswordPage first onChanged={setMe} />

  const coach = me.role === 'COACH'
  return (
    <>
      <header>
        <Link to="/" className="brand">
          <img src="/icon.svg" alt="" width="28" height="28" />
          Swim Club Tracker
        </Link>
        <nav aria-label="Main">
          <NavLink to="/practices">Practices</NavLink>
          {coach ? (
            <>
              <NavLink to="/swimmers">Swimmers</NavLink>
              <NavLink to="/groups">Groups</NavLink>
              <NavLink to="/import">Import</NavLink>
            </>
          ) : (
            <NavLink to="/times">My times</NavLink>
          )}
        </nav>
        <div className="account">
          <Link to="/password">{me.displayName}</Link>
          <button type="button" onClick={signOut}>
            Sign out
          </button>
        </div>
      </header>
      <main>
        <Routes>
          <Route path="/practices" element={<PracticesPage coach={coach} />} />
          <Route path="/password" element={<PasswordPage onChanged={setMe} />} />
          {coach ? (
            <>
              <Route path="/" element={<HomePage />} />
              <Route path="/swimmers" element={<SwimmersPage />} />
              <Route path="/swimmers/:id" element={<CoachSwimmerPage />} />
              <Route path="/groups" element={<GroupsPage />} />
              <Route path="/import" element={<ImportPage />} />
            </>
          ) : (
            <>
              <Route path="/" element={<Navigate to="/times" replace />} />
              <Route path="/times" element={<SwimmerPage id={me.swimmerId!} coach={false} />} />
            </>
          )}
          <Route
            path="*"
            element={
              <>
                <h1>Page not found</h1>
                <p>
                  <Link to="/">Go to the start page</Link>
                </p>
              </>
            }
          />
        </Routes>
      </main>
    </>
  )
}

function CoachSwimmerPage() {
  const id = Number(useParams().id)
  // The key gives each swimmer a fresh page, so a chosen event doesn't carry over.
  return <SwimmerPage key={id} id={id} coach />
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
)
