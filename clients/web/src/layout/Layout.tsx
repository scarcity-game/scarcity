import { startTransition, useState } from 'react';
import { Link, Outlet, useNavigate } from 'react-router';
import { useAuth } from '../auth/AuthProvider.tsx';
import { NewBuildNotice, RunningVersion } from '../build/NewBuildNotice.tsx';
import { Logo } from '../brand/Logo.tsx';
import { PreferencesLink } from '../prefs/PreferencesPage.tsx';
import { PageBarContext } from './PageBar.tsx';

// App shell: a header with the brand, the running version, the preferences and the session
// controls, and a <main> that each route renders into. The notice of a new version is in the
// header, where it covers nothing and moves nothing. A page puts its own bar beside the brand (`PageBar`).
export function Layout() {
  const [pageBar, setPageBar] = useState<HTMLElement | null>(null);
  return (
    <PageBarContext.Provider value={pageBar}>
      <header className="app-header">
        <div className="header-controls">
          <Link to="/" className="brand">
            <Logo size={24} />
            Scarcity
          </Link>
          <RunningVersion />
        </div>
        <div className="page-bar" ref={setPageBar} />
        <NewBuildNotice />
        <div className="header-controls">
          <ScoresLink />
          <a href="https://github.com/scarcity-game/scarcity" target="_blank" rel="noopener">
            GitHub
          </a>
          <PreferencesLink />
          <SessionControls />
        </div>
      </header>
      <main className="app-main">
        <Outlet />
      </main>
    </PageBarContext.Provider>
  );
}

function ScoresLink() {
  const { status } = useAuth();
  if (status !== 'authenticated') return null;
  return <Link to="/scores">High scores</Link>;
}

function LogoutButton() {
  const { logout } = useAuth();
  const navigate = useNavigate();
  function onClick() {
    // Router navigations are transitions; ending the session in the
    // same transition means a protected view never renders logged
    // out (which would redirect to /login?next=...) before home does.
    startTransition(() => {
      logout();
      navigate('/');
    });
  }
  return (
    <button type="button" onClick={onClick}>
      Log out
    </button>
  );
}

function SessionControls() {
  const { status, user } = useAuth();

  return (
    <nav className="session-controls" aria-label="Account">
      {status === 'checking' && <span className="session-check">Checking session…</span>}
      {status === 'anonymous' && (
        <>
          <Link to="/login">Log in</Link>
          <Link to="/register">Register</Link>
        </>
      )}
      {status === 'authenticated' && user && (
        <>
          <span className="session-user">{user.username}</span>
          <LogoutButton />
        </>
      )}
    </nav>
  );
}
