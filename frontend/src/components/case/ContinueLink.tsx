import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, type CaseSummary } from '../../api';

/**
 * Der zuletzt bearbeitete Fall in Arbeit (SCRUM-35), null solange keiner da ist.
 * Fehler werden verschluckt: ohne diese Angabe bleibt die Seite trotzdem bedienbar.
 */
export function useLastCase(): CaseSummary | null {
  const [last, setLast] = useState<CaseSummary | null>(null);
  useEffect(() => {
    let active = true;
    api
      .lastCase()
      .then((c) => {
        if (active) {
          setLast(c ?? null);
        }
      })
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);
  return last;
}

/**
 * „Weiterspielen“: öffnet den Fall direkt im Arbeitsbereich - ein begonnener Fall
 * zeigt kein Briefing, der Editor holt den zuletzt geschriebenen Text (SCRUM-36).
 */
export default function ContinueLink({ lastCase, secondary = false }: { lastCase: CaseSummary; secondary?: boolean }) {
  return (
    <Link to={`/faelle/${lastCase.id}`} className={secondary ? 'button secondary continue-link' : 'button continue-link'}>
      Weiterspielen
      <span className="continue-case">
        #{lastCase.number} {lastCase.title}
      </span>
    </Link>
  );
}
