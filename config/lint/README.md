# Java lint

Checkstyle, PMD and PMD's copy-paste detector (CPD) run on every Java module's **main** sources in `verify`
(so in CI's test command), configured once in the root `pom.xml`. A violation
fails the build. Docker builds run `package` and don't lint. Introduced in #105.

| file | what |
|---|---|
| `checkstyle.xml` | main-only limits: cyclomatic complexity 10 (a switch counts once), NPath 200, method length 60 (blank lines not counted), parameters 5, if nesting 2, for nesting 2, boolean operators 3 per expression, file length 500, switch default (long scenario tests are fine) |
| `checkstyle.xml` | main-only limits: cyclomatic complexity 10 (a switch counts once), NPath 200, method length 60 (blank lines not counted), parameters 7, if nesting 2, for nesting 2, boolean operators 3 per expression, file length 500, switch default (long scenario tests are fine) |
| `VisibilityModifier` (in `checkstyle.xml`) | main only: every field is `private` (no public, protected or package-private fields; records are unaffected). Other classes ask the object through a method instead of changing its fields, so the class keeps its own invariants. Baselined by file in `checkstyle-suppressions.xml` (2026-12-06, epic #615) |
| `checkstyle.xml` | main-only limits: cyclomatic complexity 10 (a switch counts once), NPath 200, method length 60 (blank lines not counted), parameters 7, if nesting 2, for nesting 2, boolean operators 3 per expression, file length 500, switch default (long scenario tests are fine), anonymous inner class length 15 (`AnonInnerLength`: an anonymous class over 15 lines should be a named class) |
| `checkstyle-all-sources.xml` | checks for main **and test** sources (execution `lint-checkstyle-all-sources`, mirrors `pmd-ruleset-all-sources.xml`): the naming conventions below, and hygiene: unused imports, star imports, empty catch blocks, `equals` without `hashCode`, a newline (LF) at the end of the file. Test code is code too: dead imports and swallowed exceptions hide mistakes there as well |
| (in `checkstyle-all-sources.xml`) | trailing whitespace (`RegexpSingleline` `\s+$`), main and test sources: spaces or tabs left at the end of a line make noise in diffs, and `.editorconfig` only asks editors to trim them. No baseline |
| `checkstyle-all-sources-suppressions.xml` | baseline, by file and check, for the rules of `checkstyle-all-sources.xml` (epic #615, 2026-12-06); entries go as the files are fixed |
| `CustomImportOrder` (in `checkstyle-all-sources.xml`) | import order, main and tests: static imports first, a blank line, then all the others in one block, A–Z (no blank lines between packages). One order means an added import has one place to go, so diffs stay small and branches don't conflict over it. Baselined by file in `checkstyle-all-sources-suppressions.xml` |
| `pmd-ruleset.xml` | cognitive complexity 15, GodClass, ExcessiveImports, if nesting (depth 3), CloseResource, unused private methods and locals, and `InstanceFieldInitialisedAtDeclaration` (an XPath rule: an instance field is assigned in the constructor, never at its declaration; `static` constants are exempt) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) PMD's `UnnecessaryFullyQualifiedName`, and `UnusedFormalParameter` with `checkAll=true` (a method or constructor parameter its body never reads, on any visibility: a dead parameter misleads callers about what the method uses; `checkAll=false` would see only 6 of the 26 hits, those of private methods), and `UnusedPrivateField` (a private field nothing reads or writes: dead code, delete it) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) and PMD's `UnnecessaryFullyQualifiedName`; `UnitTestShouldIncludeAssert` (a test method must assert something, or it can't fail; the rule's `extraAssertMethodNames` lists this repo's assertion styles and test helpers: `andExpect`, Mockito `verify*`, StepVerifier, `assertThrows`, Awaitility and the helpers `rejected`, `planClear`, `entity`, `eventually`, `awaitSplitParts`, `crossableAndEndsInItsOuterCells`; a new assertion helper is added there) |
| (root `pom.xml`, `default-compile`) | `-Xdoclint:reference` on the main compile: a Javadoc `{@link}`, `@see` or `@throws` naming something that does not exist fails the build. Dead links mislead readers and rot silently. No baseline; fix the comment |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) PMD's `UnnecessaryFullyQualifiedName`, and `UnusedFormalParameter` with `checkAll=true` (a method or constructor parameter its body never reads, on any visibility: a dead parameter misleads callers about what the method uses; `checkAll=false` would see only 6 of the 26 hits, those of private methods) |
| `pmd-ruleset.xml` | cognitive complexity 15, GodClass, ExcessiveImports, if nesting (depth 3), CloseResource, unused private methods and locals, and `InstanceFieldInitialisedAtDeclaration` (an XPath rule: an instance field is assigned in the constructor, never at its declaration; `static` constants are exempt), and `StaticMethodOnProjectType` (an XPath rule: a non-private `static` method whose first parameter is a class of this project belongs on that type, or on a small object holding it; factories returning their own declaring type and `main` are exempt. XPath can't read a type's package, so the rule reads it from the imports and the file's own package) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) and PMD's `UnnecessaryFullyQualifiedName` |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) and PMD's `UnnecessaryFullyQualifiedName`; `NestedTernary` (an XPath rule: a `?:` whose condition or branch is another `?:`, directly or in parentheses, is split into an if or a named method; one in a lambda body inside a branch is fine) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) and PMD's `UnnecessaryFullyQualifiedName`; and `JUnitJupiterTestShouldBePackagePrivate` (JUnit 5 test classes and test methods are package-private, not `public`: JUnit 5 doesn't need it) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) PMD's `UnnecessaryFullyQualifiedName`, and PMD's `AvoidReassigningLoopVariables` (a `for` or foreach variable is never reassigned in the loop body; use a separate local) |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) and PMD's `UnnecessaryFullyQualifiedName`; `UnusedAssignment` (a starting value that is always overwritten before any read, `total = -1` then assigned) |
| `pmd-ruleset.xml` | cognitive complexity 15, GodClass, ExcessiveImports, if nesting (depth 3), CloseResource, unused private methods and locals, and `InstanceFieldInitialisedAtDeclaration` (an XPath rule: an instance field is assigned in the constructor, never at its declaration; `static` constants are exempt), and `SwitchOnString` (an XPath rule: no `switch` on a `String` selector; dispatch on a sealed type or an enum, which the compiler checks for completeness) |
| `pmd-ruleset.xml` | cognitive complexity 15, GodClass, ExcessiveImports, if nesting (depth 3), CloseResource, unused private methods and locals, `InstanceFieldInitialisedAtDeclaration` (an XPath rule: an instance field is assigned in the constructor, never at its declaration; `static` constants are exempt), and `OptionalField` (an XPath rule: no field is typed `Optional<…>`; `Optional` is a return type, and in a field it is state that can be null, empty or present. Record components are values and exempt) |
| `FunctionalInterfaceInSignature` (in `pmd-ruleset.xml`, main only) | a `java.util.function` type (`Function`, `BiFunction`, `Supplier`, `Consumer`, `Predicate`, ...) as the type of a parameter of a non-private method or constructor, of a field, or of a record component. A named interface or a strategy object says what the function is for (`Forecast`'s `BiFunction<String, Entity, Optional<Motion>>` would be `Motions`). `Spans`, which runs work inside a span, is exempt |
| `pmd-ruleset-all-sources.xml` | rules that apply to **test sources too** (this ruleset has no `src/test` exclude): `NoFullyQualifiedClassName` (an XPath rule: no class written with its package, `java.util.List`; import it) PMD's `UnnecessaryFullyQualifiedName`, and `ArrayAsTuple` (an XPath rule: an array of a primitive type or of `Position` with one or two elements, `new double[] {t0, t1}` or `double[] best = {a, b}`, is a tuple; use a record or a small object with named parts. The values a for-each loop runs over are exempt) |
| (root `pom.xml`) | copy-paste detection, below |
| `checkstyle-suppressions.xml` | baseline: the files and checks that failed on 2026-11-13 |
| `cpd-baseline.properties` | baseline of known CPD duplicates at 75 tokens (2026-12-06, epic #615), groups of classes |
| `pmd-baseline.properties` | baseline: `class=Rule,Rule` that failed on 2026-11-13 |

## The baseline is a ratchet
- Delete an entry when the code it covers is fixed (or deleted). Entries need
  the human's OK; epic #615's rules were approved on 2026-12-06. New modules have none.
- An entry covers a whole file (Checkstyle) or class (PMD) for that check, so
  inside a baselined file a new violation of the same check slips through.
  Review catches those; the entries go away as the files are split (for
  world, with #103).
- Tests aren't linted by Checkstyle or by `pmd-ruleset.xml` (long scenario
  tests are fine; it excludes `src/test`), but follow the instance-field rule
  too (#132); to check them, temporarily remove that `exclude-pattern`.
  The rules in `pmd-ruleset-all-sources.xml` do run on tests.

## No fully qualified class names
`java.util.List<String> names` says in a dozen characters what the import
already said once, and buries the type in the line; a reader skims past the
package every time. Import the class and write its simple name. The rule
flags a class written with a package prefix (nested types such as
`Map.Entry` are fine). Only a real clash (two classes of one simple name in
one file) justifies a qualified name, and then the answer is to rename or
restructure, not to suppress. The rule needs compiled classes on PMD's
classpath to tell `Levels.Level` (a nested type) from a package, so run it
after `test-compile`, as `verify` does. There is no baseline for it.

## Copy-paste detection (#545)
`pmd:cpd-check` (execution `lint-cpd`, in `verify`) fails when a run of
**75 or more tokens** (`lint.cpd.minimumTokens`) appears twice, in main or
test sources, in the same module. Literals and identifiers are ignored
(`ignoreLiterals`, `ignoreIdentifiers`), so copies that differ only in
names and numbers (the same setup loop with 150, then 200, then 450) count as
identical.
- 75 (PMD's default is 100, lowered in epic #615): roughly ten lines of code, enough to skip
  getters, imports and boilerplate and to catch a pasted block.
- Tests are included, because that is where scenario setups get pasted.
  The plugin has one `includeTests` for PMD and CPD (the forked `cpd` goal
  ignores execution-level configuration), so `pmd-ruleset.xml` excludes
  `src/test` from the PMD rules instead.
- Fix a hit by extracting a shared helper, method or base class. The baseline is
  `cpd-baseline.properties` (CPD's own format, set on the `lint-cpd` execution; PMD's
  `pmd-baseline.properties` is a different format): one line per group of classes, and a
  duplicate whose files are all in the group is not a failure. Delete lines as code is
  fixed. Entries need the human's OK; epic #615's rules were approved on 2026-12-06. A hit
  across modules isn't seen (each module is scanned alone).
- The report is `<module>/target/cpd.xml` (`<duplication tokens lines>`
  with a `<file path line>` per copy). To list every hit without failing:

```bash
mvn -ntp -q pmd:cpd-check@lint-cpd -Dlint.failOnViolation=false
```

## Naming conventions (#559)
`checkstyle-all-sources.xml` (execution `lint-checkstyle-all-sources`, in `verify`)
turns on `MethodName`, `MemberName`, `ParameterName`, `LocalVariableName`,
`TypeName` and `ConstantName` with Checkstyle's **default patterns**
(camelCase members, methods, parameters and locals; UpperCamelCase types;
`UPPER_SNAKE_CASE` for `static final` constants). The codebase had no
deliberate convention that differs; the only violations were the loggers,
`private static final Logger log`, now `LOG`.
- Unlike `checkstyle.xml` it also runs over **test** sources (a separate
  execution, because `checkstyle.xml` is main-only and carries the
  complexity limits).
- `IllegalIdentifierName` forbids Checkstyle's default illegal names plus `tmp`, `obj`, `data`, `res`, `val`, `list`, `map`, `arr`, `kv`, `sb`: a name should say what the thing is. Baselined per file (epic #615).
- **Short names** (epic #615): `ParameterName`, `LocalVariableName` and `PatternVariableName` require
  `^(_|[ijkxyz]|d[xy]|[a-z][a-zA-Z0-9]+)$`: at least two characters, so a reader can tell what a
  value is. Geometry keeps `x`, `y`, `z`, `dx`, `dy`; loop counters keep `i`, `j`, `k`
  (`allowOneCharVarInForLoop`); `catch (… e)` stays (`CatchParameterName` is default). Today's
  hits are baselined per file in `checkstyle-all-sources-suppressions.xml` and get fixed one file at a time.
- `LambdaParameterName` is stricter than the default: a lambda parameter has
  two or more characters (`entry`, not `e`), or is the unnamed `_`. A one-letter
  name makes the reader look up the type to know what the lambda works on. It
  is baselined by file (epic #615).
- The other naming checks have no baseline and no suppressions. A name that can't change (a JSON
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
