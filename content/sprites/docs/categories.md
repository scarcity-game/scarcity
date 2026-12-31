# Creature categories

A category is a **silhouette**: every creature in it shares the frames and differs
only by colours and overlays (`../AGENTS.md`). Each line says what the shape is and
what keeps it apart from its nearest neighbours. Keep both when redrawing one.
Slots, anchors and sample colours are in `../sprites.json`, motion in
`../scripts/draw/`.

## People and near-people
- **`humanoid`**: a person, upright, arms at the sides. The model the others differ
  from.
- **`smallfolk`**: half the box high, big head, big ears or nose, short legs. Apart
  from `humanoid`: half its height, bandy legs.
- **`giant`**: a hunched brute filling the box, huge arms to the knees, small low
  head. Apart from `humanoid`: much wider, hunched.
- **`titan`**: a giant person standing upright, tiny bearded head over huge square
  shoulders. Apart from `humanoid` (slim body, round head) and `giant` (hunched).
- **`shambler`**: a stooped corpse, head hanging, both arms stretched ahead, ragged
  tunic. Apart from `humanoid` (upright) and `skeleton` (bones).
- **`skeleton`**: skull, ribcage, gaps where flesh would be. Apart from `humanoid`
  (holes through it) and `spectre` (it has legs).
- **`spectre`**: a hooded robe floating on a ragged hem, dark face, two eyes. Apart
  from `humanoid`: no legs, it floats.
- **`demon`**: horns, bat wings behind the shoulders, a pointed tail. Apart from
  `humanoid` (horns, wings) and `bat` (a body on legs).

## Beasts
- **`rodent`**, **`canine`**: the small and the middling four-legged beast. A canine
  has a long body, pointed ears and muzzle and a raised tail.
- **`feline`**: lean and arched, tail curled up. Apart from `canine`: rounder head,
  no muzzle, lower and longer body.
- **`bear`**: a huge round body with a shoulder hump, thick short legs, round low
  head. Apart from `canine` (long, pointed) and `ungulate` (long legs, hooves).
- **`ungulate`**: a barrel body high on four long straight legs, hooves, horns. Apart
  from `canine`: taller, bigger, hooves.
- **`swine`**: a heavy wedge, high at the shoulders under a saw-toothed bristle ridge,
  no neck, a big low head with a flat-ended snout and curved tusks, short legs. Apart
  from `bear`, `canine` and `rodent` (smooth backs) and `ungulate` (long legs, a neck).
- **`bird`**: an egg-shaped body upright on two thin legs, beak, folded wing. Apart
  from `bat`: wings folded, standing, a beak.
- **`bat`**: webbed wings spread to both edges, a small furred body, big ears. Apart
  from `insect` (wings with bones, ears) and `demon` (all wing, no limbs).

## Reptiles
- **`serpent`**: an S on the ground rising to a raised head. Apart from `lizard`: no
  legs.
- **`lizard`**: long and low, four short splayed legs, tail on the ground. Apart from
  `dragon` (no wings, small) and `serpent` (legs).
- **`drake`**: a low wingless reptile between crocodile and monitor: long thick tail, swept-back horns,
  crest of spines, heavy toothed jaw.
  Apart from `dragon` (wings, long neck) and `lizard` (small, low, splayed).
- **`dragon`**: heavy, four-legged, wings raised high, a long neck to a horned head.
  Apart from `lizard` (wings, size, neck) and `bat` (a body on legs).

## Crawlers
- **`arachnid`**: a round abdomen, a smaller head, eight legs bent high. Apart from
  `insect` (no wings, on the ground) and `canine` (no neck, no straight legs).
- **`insect`**: a striped body hovering between two clear oval wings. Apart from
  `bat` (no fur, no webbing) and `arachnid` (it flies; the wings are the read).
- **`ant`**: a round head, a thin waist, a big shiny abdomen, six long legs. Apart
  from `insect` (wings), `beetle` (a dome) and `arachnid` (round body, eight legs).
- **`beetle`**: a tall domed shell with a seam, a horn and jaws. Apart from `insect`
  (striped, hovering) and `ant` (three parts).
- **`centipede`**: a low wave of segments, a pair of legs under each. Apart from
  `serpent` (no legs, raised head) and `arachnid`.

## Shapeless
- **`ooze`**: a wet dome on the ground, bits floating inside. Apart from `stash` and
  `rubble` (soft and shiny, it moves) and `fungus` (no stem).
- **`eye`**: a big floating ball with one huge eye and trailing stalks. Apart from
  `ooze` (floats, round).
- **`fungus`**: a broad spotted cap on a thick rooted stem. Apart from `ooze`
  (a stem).

- **`lichen`**: flat crusty lobes run together. Apart from `ooze` (no dome, no shine).
- **`statue`**: a grey figure with a staff on a stepped plinth. Apart from `humanoid`
  (one colour, the plinth).
- **`gravestone`**: a rounded slab with a cross on a mound.
- **`stalagmite`**: three stone spikes, the middle one tall.
- **`brazier`**: a bowl of flames on three legs, in a glow.
- **`banner`**: a swallow-tailed cloth, seen like the lamp, its pole along the wall to
  the left.
- **`reeds`**: upright stems, two with brown heads.

## Marks on the ground
Flat, with no outline, seen from above, three shapes each.
- **`floor-stain`**: a dark blot dried in a paler ring. Apart from `splatter` (red,
  fingers, drops) and `puddle` (no shine).
- **`mould`**: ragged pale tufts with dark spores and strays. Apart from `lichen` (a
  crust with an edge) and `ooze` (no outline, no dome).
- **`scorch`**: soot thinning outwards in faint tongues, flecks of ash.
- **`scuffs`**: a few pale scrapes side by side or crossed.
- **`floor-crack`**: a dark jagged line with branches and a lit lip.
- **`weeds`**: thin blades round a few roots. **`fern`**: a few curling, toothed fronds.
- **`puddle`**: dark water, a damp edge, a dull shine on two sides. Apart from
  `hot-pool` (no rim, no steam).
- **`pebbles`**: a scatter of dull little stones. Apart from `stone` (one, outlined).

## On a wall's face
The lights are all small, with a faint glow at most: they stand out less than a creature, an item
or the stairs. Fire is amber; only the magic one is teal. All are seen from above.
- **`lamp`**: a flame in a holder on a bracket.
- **`wall-torch`**: a stick slanting through an iron ring, a flame at its end.
- **`candles`**: three candles, each on an iron arm of its own, fanned out.
- **`lantern`**: an eight-sided cap over lit glass, on an arm.
- **`skull-candle`**: a skull on a ledge, its face outward, a candle stub on its crown.
- **`witch-light`**: a ball of light apart from a metal finger.
- **`glow-worms`**: pale points on the wall and on short threads out from it, no fixture.
- **`glowing-ooze`**: a flat bead along the wall with short drips from it. Apart from `ooze` (no dome, no outline).
- **`gargoyle`**, **`wall-altar`**: worn reliefs, carved into the wall and in its own tone,
  only darker and lighter: a horned, winged or maned face; a shallow niche with a slab
  and a bowl, an idol or a standing stone. No outline, no colour, nothing on the floor, no
  louder than `wall-crack`: they are not to look like something to use or fight.
- **`wall-crack`**: a crack that opens at the wall's face, crumbs at its foot.
- **`damp`**: a dark patch on the wall that runs down onto the floor, specks of mould.
- **`ivy`**: a stem along the wall with three-pointed leaves.

## Not drawn
Elementals and vortices, golems, worms, centaurs and nagas, merfolk and fish. Most
can borrow a category until they have one.
