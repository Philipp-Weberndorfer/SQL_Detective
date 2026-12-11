import type { ReactNode } from 'react';

/**
 * Zeigt `so markierte` Stellen als Code - der KI-Detektiv setzt Tabellen- und
 * Spaltennamen in Backticks. Alles andere bleibt reiner Text (kein HTML aus
 * der Antwort, also auch kein Weg für eingeschleustes Markup).
 */
export default function InlineCode({ text }: { text: string }): ReactNode {
  return text.split(/(`[^`\n]+`)/g).map((part, i) =>
    part.length > 2 && part.startsWith('`') && part.endsWith('`') ? <code key={i}>{part.slice(1, -1)}</code> : part,
  );
}
