import { Link } from 'react-router-dom';
import { useAuth } from '../auth';
import ContinueLink, { useLastCase } from '../components/case/ContinueLink';

export default function HomePage() {
  const { user } = useAuth();

  return (
    <section className="hero">
      <h1>Learn SQL by Crime</h1>
      <p className="lead">
        Löse Kriminalfälle, indem du SQL-Abfragen gegen eine Ermittlungsdatenbank schreibst. Ein KI-Detektiv hilft dir
        mit Hinweisen – aber niemals mit der fertigen Lösung.
      </p>
      <div className="actions">
        {user ? (
          <PlayerActions />
        ) : (
          <>
            <Link to="/login" className="button">
              Anmelden
            </Link>
            <Link to="/register" className="button secondary">
              Konto anlegen
            </Link>
          </>
        )}
      </div>
    </section>
  );
}

/** Angemeldet: zuerst „Weiterspielen“, wenn ein Fall in Arbeit ist (SCRUM-35). */
function PlayerActions() {
  const lastCase = useLastCase();
  return (
    <>
      {lastCase && <ContinueLink lastCase={lastCase} />}
      <Link to="/faelle" className={lastCase ? 'button secondary' : 'button'}>
        Zu den Fällen
      </Link>
    </>
  );
}
