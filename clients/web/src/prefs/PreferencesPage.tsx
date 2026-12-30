import { useId, type KeyboardEvent } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router';
import { KeysPreferences } from '../keys/KeysPreferences.tsx';
import { field } from '../resources/fields.ts';
import {
  PREFERENCE_SECTIONS,
  type ChoiceItem,
  type PreferenceItem,
  type SubsetItem,
  type SwitchItem,
} from './catalogue.ts';
import { MessagesPreferences } from './MessagesPreferences.tsx';
import { usePreference } from './store.ts';

function SwitchControl({ item }: { item: SwitchItem }) {
  const [on, set] = usePreference(item.preference);
  const hintId = useId();
  return (
    <div className="pref-item">
      <label>
        <input
          type="checkbox"
          checked={on}
          aria-describedby={hintId}
          onChange={(event) => set(event.target.checked)}
        />
        {item.label}
      </label>
      <p id={hintId} className="pref-hint">
        {item.hint}
      </p>
    </div>
  );
}

function ChoiceControl({ item }: { item: ChoiceItem }) {
  const [value, set] = usePreference(item.preference);
  const id = useId();
  const hintId = useId();
  return (
    <div className="pref-item">
      <label htmlFor={id}>{item.label} </label>
      <select
        id={id}
        value={value}
        aria-describedby={hintId}
        onChange={(event) => set(Number(event.target.value))}
      >
        {item.options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <p id={hintId} className="pref-hint">
        {item.hint}
      </p>
    </div>
  );
}

function SubsetControl({ item }: { item: SubsetItem }) {
  const [chosen, set] = usePreference(item.preference);
  const hintId = useId();
  return (
    <div className="pref-item" role="group" aria-label={item.label} aria-describedby={hintId}>
      <span>{item.label}</span>
      {item.options.map(({ value, label }) => (
        <label key={value}>
          <input
            type="checkbox"
            checked={chosen.includes(value)}
            onChange={(event) =>
              set(
                event.target.checked ? [...chosen, value] : chosen.filter((each) => each !== value),
              )
            }
          />
          {label}
        </label>
      ))}
      <p id={hintId} className="pref-hint">
        {item.hint}
      </p>
    </div>
  );
}

/** The control for one item, by its kind. */
function PreferenceControl({ item }: { item: PreferenceItem }) {
  switch (item.kind) {
    case 'switch':
      return <SwitchControl item={item} />;
    case 'choice':
      return <ChoiceControl item={item} />;
    case 'subset':
      return <SubsetControl item={item} />;
  }
}

function GeneralPreferences() {
  return (
    <>
      {PREFERENCE_SECTIONS.map((section) => (
        <fieldset key={section.title} className="pref-section">
          <legend>{section.title}</legend>
          {section.items.map((item) => (
            <PreferenceControl key={item.preference.storageKey} item={item} />
          ))}
        </fieldset>
      ))}
    </>
  );
}

const TABS = [
  { id: 'general', label: 'General' },
  { id: 'keys', label: 'Keys' },
  { id: 'messages', label: 'Messages' },
] as const;
type TabId = (typeof TABS)[number]['id'];

function tabFrom(search: string | null): TabId {
  return TABS.find((entry) => entry.id === search)?.id ?? 'general';
}

function backTarget(state: unknown): string {
  const from = field<unknown>(state, 'from');
  // Only a same-origin path: the state is set by our own link, but a history entry may be old.
  return typeof from === 'string' && /^\/(?!\/)/.test(from) ? from : '/';
}

/** The header's link to the page; it remembers where it was clicked so the page can go back. */
export function PreferencesLink() {
  const { pathname, search, state } = useLocation();
  const onPage = pathname === '/preferences';
  return (
    <Link to="/preferences" state={{ from: onPage ? backTarget(state) : pathname + search }}>
      Preferences
    </Link>
  );
}

function Tabs({ tab, select }: { tab: TabId; select: (id: TabId) => void }) {
  function onKeyDown(event: KeyboardEvent) {
    const stepMap: Record<string, number> = { ArrowRight: 1, ArrowLeft: -1 };
    const step = stepMap[event.key] ?? 0;
    if (step === 0) return;
    const index = (TABS.findIndex((entry) => entry.id === tab) + step + TABS.length) % TABS.length;
    const id = TABS[index]?.id ?? 'general';
    select(id);
    document.getElementById(`pref-tab-${id}`)?.focus();
  }
  return (
    <div role="tablist" aria-label="Preferences" className="pref-tabs" onKeyDown={onKeyDown}>
      {TABS.map((entry) => (
        <button
          key={entry.id}
          id={`pref-tab-${entry.id}`}
          type="button"
          role="tab"
          aria-selected={tab === entry.id}
          aria-controls="pref-panel"
          tabIndex={tab === entry.id ? 0 : -1}
          onClick={() => select(entry.id)}
        >
          {entry.label}
        </button>
      ))}
    </div>
  );
}

const PANELS = {
  general: GeneralPreferences,
  keys: KeysPreferences,
  messages: MessagesPreferences,
};

/**
 * The preferences page (`/preferences`): General, Keys and Messages tabs, the tab in `?tab=`. Every
 * choice takes effect at once and is remembered in this browser. "Back" returns to where the
 * link was clicked.
 */
export function PreferencesPage() {
  const { state } = useLocation();
  const [params, setParams] = useSearchParams();
  const tab = tabFrom(params.get('tab'));
  const Panel = PANELS[tab];
  function select(id: TabId) {
    return setParams(id === 'general' ? {} : { tab: id }, { replace: true, state });
  }
  return (
    <section className="pref-page">
      <header className="pref-header">
        <h1>Preferences</h1>
        <Link to={backTarget(state)}>Back</Link>
      </header>
      <Tabs tab={tab} select={select} />
      <div id="pref-panel" role="tabpanel" aria-labelledby={`pref-tab-${tab}`}>
        <Panel />
      </div>
      <p className="pref-hint">Saved in this browser.</p>
    </section>
  );
}
