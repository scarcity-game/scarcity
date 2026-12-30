import { strikeOddsPath, throwOddsPath, type DamageCurve, type Odds } from '../api/odds.ts';
import { useOdds } from '../game/control/useOdds.ts';
import type { Resource } from '../resources/cache.ts';
import { resourceName } from '../resources/resourceName.ts';
import { useShowWindow } from '../windows/ShowWindow.ts';
import { BellChart } from './Chart.tsx';
import { DamageChart, SpreadRows, waysOf } from './DamageChart.tsx';
import { plainNumber, quantityOf } from './facts.ts';
import { percentOf, ShownText, signed } from './sheetParts.tsx';
import { LinkButton } from './SheetLink.tsx';
import { plain } from './sheetWords.ts';
import { SumRow } from './SumTable.tsx';

interface OddsWindowProps {
  striker: Resource;
  target: Resource;
  /** What is thrown; without it is a strike. */
  item?: Resource;
}

/** One side of a hit: a number of `of`, which opens to what it is made of. */
function Side({
  of,
  part,
  words,
  value,
}: {
  of: Resource;
  part: string;
  words: string;
  value: number;
}) {
  const show = useShowWindow();
  return (
    <SumRow shown={plainNumber(value)}>
      <LinkButton onOpen={() => show({ kind: 'part', id: of.id, part })}>{words}</LinkButton> of{' '}
      {resourceName(of)}
    </SumRow>
  );
}

function HitTable({ striker, target, item, odds }: OddsWindowProps & { odds: Odds }) {
  const { mean, sd, chance, accuracy, evasion, crushing } = odds.hit;
  const aim = item ? 'accuracy:throw' : 'accuracy:strike';
  return (
    <table className="sum">
      <tbody>
        <Side of={striker} part={aim} words="accuracy" value={accuracy} />
        <Side of={target} part="evasion" words="evasion" value={evasion} />
      </tbody>
      <tfoot>
        <SumRow shown={signed(mean, plainNumber(mean))}>mean: ln(accuracy / evasion)</SumRow>
        <SumRow shown={plainNumber(sd)}>luck: the standard deviation (sd)</SumRow>
        <tr className="sum-total">
          <th scope="row">chance to hit: above 0</th>
          <td title={percentOf(chance).title}>{percentOf(chance).value}</td>
        </tr>
        <SumRow shown={percentOf(crushing.chance)}>
          chance of a crushing blow, far over the evasion: above {plainNumber(crushing.above).value}
        </SumRow>
      </tfoot>
    </table>
  );
}

function CurveRows({ of, curve }: { of: string; curve: DamageCurve }) {
  return (
    <>
      <SumRow shown={quantityOf(curve.mean, 'hp')}>{of} on average</SumRow>
      <SpreadRows curve={curve} />
    </>
  );
}

function DamageTable({ striker, item, odds }: OddsWindowProps & { odds: Odds }) {
  const show = useShowWindow();
  const { damage, duration } = odds;
  const part = item ? 'damage:throw' : 'damage:strike';
  return (
    <table className="sum">
      <tbody>
        <SumRow shown={quantityOf(damage.mean, 'hp')}>
          <LinkButton onOpen={() => show({ kind: 'part', id: striker.id, part })}>
            damage
          </LinkButton>{' '}
          of a hit on average, after armour
        </SumRow>
        <CurveRows of="a plain hit" curve={damage.plain} />
        <CurveRows of="a crushing blow" curve={damage.crushing} />
        {damage.procs.map((proc) => (
          <SumRow key={proc.name} shown={percentOf(proc.chance)}>
            chance that a hit is a {plain(proc.name)}, for{' '}
            <ShownText shown={plainNumber(proc.damage)} /> times the damage
          </SumRow>
        ))}
        <SumRow shown={quantityOf(duration, 'time')}>time it takes</SumRow>
      </tbody>
    </table>
  );
}

/** What a strike or a throw would draw now, and why, by the server's odds. */
export function OddsWindow(props: OddsWindowProps) {
  const { striker, target, item } = props;
  const path = item
    ? throwOddsPath(striker.id, target.id, item.id)
    : strikeOddsPath(striker.id, target.id);
  const odds = useOdds(path, `${striker.version} ${target.version}`);
  if (odds === null) return <p>There are no odds of it now.</p>;
  return (
    <>
      <BellChart
        label="The hit draw"
        {...odds.hit}
        threshold={0}
        crushing={odds.hit.crushing.above}
      />
      <HitTable {...props} odds={odds} />
      <DamageChart label="The damage of a hit" mean={odds.damage.mean} curves={waysOf(odds)} />
      <DamageTable {...props} odds={odds} />
    </>
  );
}
