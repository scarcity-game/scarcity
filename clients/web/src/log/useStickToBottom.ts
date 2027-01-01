import { useLayoutEffect, useRef } from 'react';

/** Keeps a list at its bottom, where the newest is, while the player is there. */
export function useStickToBottom() {
  const ref = useRef<HTMLDivElement>(null);
  const stuck = useRef(true);
  // After every render: a new line, or something beside the list that made it smaller.
  useLayoutEffect(() => {
    const el = ref.current;
    if (el && stuck.current) el.scrollTop = el.scrollHeight;
  });
  function onScroll() {
    const el = ref.current;
    if (el) stuck.current = el.scrollHeight - el.scrollTop - el.clientHeight < 8;
  }
  return { ref, onScroll };
}
