const SHOWN: Intl.DateTimeFormatOptions = { dateStyle: 'medium', timeStyle: 'short' };

/** A wall time (ISO 8601) in the reader's own time zone, to the minute, with what the server sent on hover. */
export function WallTime({ at }: { at: string }) {
  return (
    <time dateTime={at} title={at}>
      {new Date(at).toLocaleString([], SHOWN)}
    </time>
  );
}
