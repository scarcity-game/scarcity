/** When something was said: the time of day, and the date on hover. */
export function ChatTime({ at }: { at: string }) {
  const time = new Date(at);
  return (
    <time className="chat-time" dateTime={at} title={time.toLocaleString()}>
      {time.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: false })}
    </time>
  );
}
