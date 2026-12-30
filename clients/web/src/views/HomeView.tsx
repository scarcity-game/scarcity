import { Link } from 'react-router';
import { useAuth } from '../auth/AuthProvider.tsx';
import { Masthead } from '../brand/Logo.tsx';
import { SessionCheck } from '../auth/SessionCheck.tsx';

export function HomeView() {
  const { status, user } = useAuth();
  return (
    <div className="front">
      <h1>
        <Masthead />
      </h1>
      <p>Hello, world. The dungeon is being dug.</p>
      {status === 'checking' && <SessionCheck />}
      {status === 'authenticated' && user && (
        <p role="status" aria-label="Signed in">
          Welcome, {user.username}. <Link to="/games">Games</Link>.
        </p>
      )}
      {status === 'anonymous' && (
        <p>
          <Link to="/login">Log in</Link> or <Link to="/register">register</Link> to play.
        </p>
      )}
    </div>
  );
}
