import type { Operation, Step } from '../api/sheet.ts';
import { exactNumber, formatNumber } from '../format/units.ts';
import { stepWords } from './sheetWords.ts';

const SIGNS: Record<Exclude<Operation, 'base' | 'soft'>, string> = {
  add: '+',
  subtract: '−',
  multiply: '×',
  divide: '÷',
  power: '^',
};

/** What an operation does with `value`: "×1.705", or "ln(1 + it / 4)" for the rules' diminishing returns. */
function operationText(operation: Operation, value: string): string {
  if (operation === 'base') return value;
  return operation === 'soft' ? `ln(1 + it / ${value})` : `${SIGNS[operation]}${value}`;
}

function Cells({ step }: { step: Step }) {
  const { operation, value, result } = step;
  return (
    <>
      <span className="sheet-label">{stepWords(step)}</span>
      <span title={operationText(operation, exactNumber(value))}>
        {operationText(operation, formatNumber(value))}
      </span>
      {operation !== 'base' && (
        <span className="sheet-result" title={`= ${exactNumber(result)}`}>
          = {formatNumber(result)}
        </span>
      )}
    </>
  );
}

function StepItem({ step }: { step: Step }) {
  if (step.steps === undefined)
    return (
      <li className="sheet-line">
        <Cells step={step} />
      </li>
    );
  return (
    <li>
      <details>
        <summary className="sheet-line">
          <Cells step={step} />
        </summary>
        <StepList steps={step.steps} />
      </details>
    </li>
  );
}

/** How a number is worked out, one step on from the other, each open to the steps of its own value. */
export function StepList({ steps }: { steps: readonly Step[] }) {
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
