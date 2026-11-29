# Java lint

Checkstyle, PMD and PMD's copy-paste detector (CPD) run on every Java module's **main** sources in `verify`
(so in CI's test command), configured once in the root `pom.xml`. A violation
fails the build. Docker builds run `package` and don't lint. Introduced in #105.

| file | what |
|---|---|
| `checkstyle.xml` | limits: cyclomatic complexity 10 (a switch counts once), NPath 200, method length 60 (blank lines not counted), parameters 7, if nesting 2, for nesting 2, boolean operators 3 per expression, file length 500; plus unused/star imports, empty catch, switch default, equals/hashCode, a newline (LF) at the end of the file |
| `checkstyle-naming.xml` | naming conventions, below; run over main **and test** sources |
| `pmd-ruleset.xml` | cognitive complexity 15, GodClass, ExcessiveImports, if nesting (depth 3), CloseResource, unused private methods and locals, and `InstanceFieldInitialisedAtDeclaration` (an XPath rule: an instance field is assigned in the constructor, never at its declaration; `static` constants are exempt) |
| (root `pom.xml`) | copy-paste detection, below |
| `checkstyle-suppressions.xml` | baseline: the files and checks that failed on 2026-11-13 |
| `pmd-baseline.properties` | baseline: `class=Rule,Rule` that failed on 2026-11-13 |

## The baseline is a ratchet
- Delete an entry when the code it covers is fixed (or deleted). Never add
  one without the human's OK. New modules have none.
- An entry covers a whole file (Checkstyle) or class (PMD) for that check, so
  inside a baselined file a new violation of the same check slips through.
  Review catches those; the entries go away as the files are split (for
  world, with #103).
- Tests aren't linted by Checkstyle or PMD (long scenario tests are fine;
  `pmd-ruleset.xml` excludes `src/test`), but follow the instance-field rule
  too (#132); to check them, temporarily remove that `exclude-pattern`.

## Copy-paste detection (#545)
`pmd:cpd-check` (execution `lint-cpd`, in `verify`) fails when a run of
**100 or more tokens** (`lint.cpd.minimumTokens`) appears twice, in main or
test sources, in the same module. Literals and identifiers are ignored
(`ignoreLiterals`, `ignoreIdentifiers`), so copies that differ only in
names and numbers (the same setup loop with 150, then 200, then 450) count as
identical.
- 100 is PMD's default: roughly a dozen lines of code, enough to skip
  getters, imports and boilerplate and to catch a pasted block.
- Tests are included, because that is where scenario setups get pasted.
  The plugin has one `includeTests` for PMD and CPD (the forked `cpd` goal
  ignores execution-level configuration), so `pmd-ruleset.xml` excludes
  `src/test` from the PMD rules instead.
- Fix a hit by extracting a shared helper, method or base class. There is no
  baseline for CPD and none may be added without the human's OK. A hit
  across modules isn't seen (each module is scanned alone).
- The report is `<module>/target/cpd.xml` (`<duplication tokens lines>`
  with a `<file path line>` per copy). To list every hit without failing:

```bash
mvn -ntp -q pmd:cpd-check@lint-cpd -Dlint.failOnViolation=false
```

## Naming conventions (#559)
`checkstyle-naming.xml` (execution `lint-checkstyle-naming`, in `verify`)
turns on `MethodName`, `MemberName`, `ParameterName`, `LocalVariableName`,
`TypeName` and `ConstantName` with Checkstyle's **default patterns**
(camelCase members, methods, parameters and locals; UpperCamelCase types;
`UPPER_SNAKE_CASE` for `static final` constants). The codebase had no
deliberate convention that differs; the only violations were the loggers,
`private static final Logger log`, now `LOG`.
- Unlike the other checks it also runs over **test** sources (it is a
  separate execution because `checkstyle.xml` is main-only and carries the
  complexity limits).
- It has no baseline and no suppressions. A name that can't change (a JSON
  wire key: record components are the wire format) is reported to the human,
  not suppressed.

## Run it
From a module directory, like CI:

```bash
mvn -B -q -f ../../pom.xml -pl <module> -am verify -DskipTests
```

Only the lint, all modules, from the root:

```bash
mvn -ntp -q checkstyle:check@lint-checkstyle pmd:check@lint-pmd
```

Reports land in `<module>/target/checkstyle-result.xml` and `target/pmd.xml`.
To look at every violation without failing (when regenerating the baseline),
add `-Dlint.failOnViolation=false`.

PMD is configured with `outputFormat=xdoc`. Without it, `pmd:check`'s forked
`pmd` report renders a site page and looks up `site.xml` of every parent pom
on Maven Central (Spring Boot has none, so nothing can be cached), and a 429
from Central fails the build (#229). With it nothing in `verify` asks for a
site descriptor; `pmd.xml`, which `check` reads, is written either way.

`.mvn/` at the repo root makes `${maven.multiModuleProjectDirectory}` the
root even when Maven runs from a module with `-f ../../pom.xml`. That is how
the modules find this directory.
