import type { Breakdown, Operation, Step } from '../api/sheet.ts';
import { exactNumber, formatNumber } from '../format/units.ts';
import type { Shown } from './facts.ts';
import { stepWords } from './sheetWords.ts';

const SIGNS: Record<Exclude<Operation, 'base' | 'soft'>, string> = {
  add: '+',
  subtract: '−',
  multiply: '×',
  divide: '÷',
  power: '^',
};

/** What an operation does with `value`: "×1.705", or "ln(1 + it / 4)" for the rules' diminishing returns. */
export function operationText(operation: Operation, value: string): string {
  if (operation === 'base') return value;
  return operation === 'soft' ? `ln(1 + it / ${value})` : `${SIGNS[operation]}${value}`;
}

export function operationShown(operation: Operation, value: number): Shown {
  return {
    value: operationText(operation, formatNumber(value)),
    title: operationText(operation, exactNumber(value)),
  };
}

function Cells({ words, shown, result }: { words: string; shown: Shown; result?: number }) {
  return (
    <>
      <span className="sheet-label">{words}</span>
      <span title={shown.title}>{shown.value}</span>
      {result !== undefined && (
        <span className="sheet-result" title={`= ${exactNumber(result)}`}>
          = {formatNumber(result)}
        </span>
      )}
    </>
  );
}

function StepItem({ step }: { step: Step }) {
  const cells = (
    <Cells
      words={stepWords(step)}
      shown={operationShown(step.operation, step.value)}
      result={step.operation === 'base' ? undefined : step.result}
    />
  );
  if (step.steps === undefined) return <li className="sheet-line">{cells}</li>;
  return (
    <li>
      <details>
        <summary className="sheet-line">{cells}</summary>
        <Steps steps={step.steps} />
      </details>
    </li>
  );
}

function Steps({ steps }: { steps: readonly Step[] }) {
  // Two items may share a name. A step's place is what it is, so it stays open when the numbers change.
  const placed = steps.map((step, place) => ({ step, key: `${place} ${step.label}` }));
  return (
    <ol className="sheet-steps">
      {placed.map(({ step, key }) => (
        <StepItem key={key} step={step} />
      ))}
    </ol>
  );
}

/** Whether there is nothing to open: one step, which is the number itself. */
function isGiven({ steps }: Breakdown): boolean {
  return steps.length === 1 && steps[0]?.steps === undefined && steps[0]?.name === undefined;
}

/** A derived number: it opens to the steps it is made of, and each step to those of its own value. A given one is only shown. */
export function BreakdownRow(props: { label: string; shown: Shown; breakdown: Breakdown }) {
  const { label, shown, breakdown } = props;
  if (isGiven(breakdown)) {
    return (
      <p className="sheet-line" data-fact={label}>
        <Cells words={label} shown={shown} />
      </p>
    );
  }
  return (
    <details className="sheet-breakdown" data-fact={label}>
      <summary className="sheet-line">
        <Cells words={label} shown={shown} />
      </summary>
      <Steps steps={breakdown.steps} />
    </details>
  );
}
