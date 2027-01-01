import { useLayoutEffect, useRef } from 'react';

/**
 * Keeps a list at its bottom, where the newest is, while the user is there. `onBottom` is called
 * whenever its end is in sight.
 */
export function useStickToBottom(onBottom?: () => void) {
  const ref = useRef<HTMLDivElement>(null);
  const stuck = useRef(true);
  // After every render: a new line, or something beside the list that made it smaller.
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || !stuck.current) return;
    el.scrollTop = el.scrollHeight;
    onBottom?.();
  });
  function onScroll() {
    const el = ref.current;
    if (!el) return;
    stuck.current = el.scrollHeight - el.scrollTop - el.clientHeight < 8;
    if (stuck.current) onBottom?.();
  }
  return { ref, onScroll };
}
