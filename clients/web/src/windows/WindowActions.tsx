const ICONS = {
  expand: 'M6 2H2v4M2 2l4.5 4.5M10 14h4v-4M14 14l-4.5-4.5',
  dock: 'M2 6.5h4.5V2M6.5 6.5L2 2M14 9.5H9.5V14M9.5 9.5L14 14',
  popOut: 'M7 3H2v11h11V9M9.5 2H14v4.5M14 2L7.5 8.5',
  close: 'M3 3l10 10M13 3L3 13',
} as const;

function IconButton(props: { icon: keyof typeof ICONS; label: string; onClick: () => void }) {
  const { icon, label, onClick } = props;
  return (
    <button
      type="button"
      className="window-action"
      aria-label={label}
      title={label}
      onClick={onClick}
    >
      <svg viewBox="0 0 16 16" aria-hidden="true">
        <path d={ICONS[icon]} />
      </svg>
    </button>
  );
}

export interface WindowActionsProps {
  /** What the window is called. */
  label: string;
  /** Floats it over the page; with `onDock` it floats already. */
  onExpand?: () => void;
  /** Puts it back in its column. */
  onDock?: () => void;
  onPopOut: () => void;
  onClose: () => void;
}

/** What can be done with any window, the log under the actions too: larger or back, a browser window of its own, close. */
export function WindowActions({ label, onExpand, onDock, onPopOut, onClose }: WindowActionsProps) {
  return (
    <span className="window-actions">
      {onExpand && <IconButton icon="expand" label={`Expand ${label}`} onClick={onExpand} />}
      {onDock && <IconButton icon="dock" label={`Put ${label} back`} onClick={onDock} />}
      <IconButton icon="popOut" label={`${label} in its own browser window`} onClick={onPopOut} />
      <IconButton icon="close" label={`Close ${label}`} onClick={onClose} />
    </span>
  );
}
