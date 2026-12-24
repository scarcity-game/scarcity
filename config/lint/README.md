# Java lint

Checkstyle and PMD run on every Java module in `verify`, configured once in the root `pom.xml`. A
violation fails the build. Docker builds run `package` and don't lint. The rules, their limits and
their reasons are in the files:

| file | what |
|---|---|
| `checkstyle.xml` | main sources only: size and complexity limits, private fields |
| `checkstyle-all-sources.xml` | main and test sources: names, imports, whitespace, hygiene |
| `pmd-ruleset.xml` | main sources only: complexity, unused code, design rules |
| `pmd-ruleset-all-sources.xml` | main and test sources: qualified names, dead code, test rules |
| `checkstyle-suppressions.xml`, `checkstyle-all-sources-suppressions.xml`, `pmd-baseline.properties` | the baselines |

The main compile also runs `-Xdoclint:reference`: a Javadoc link to something that doesn't exist
fails the build. It has no baseline; fix the comment.

## Rules
- **The baseline is a ratchet.** Delete an entry when its code is fixed or gone. Adding one needs the
  human's OK. New modules have none.
- An entry covers a whole file (Checkstyle) or class (PMD) for that check, so a new violation of the
  same check in it slips through. Review catches those.
- A method over a limit gets split, not suppressed.
- **Never rename a JSON wire key to satisfy a naming rule**, and don't suppress it: record components
  are the wire format. Report it to the human.
- Import classes; never write one with its package. When two classes in a file share a simple name,
  rename or restructure.
- A new assertion helper is added to `extraAssertMethodNames` of `UnitTestShouldIncludeAssert` in
  `pmd-ruleset-all-sources.xml`, or the tests that use only it fail the lint.
- Long scenario tests are fine: the size and complexity limits skip tests. Tests still assign instance
  fields in the constructor, though that rule doesn't check them.
- Keep PMD's `outputFormat` at `xdoc`: the site renderer looks up every parent pom's `site.xml` on
  Maven Central, whose 429s fail the build.

## Run it
From a module directory, tests skipped:

```bash
mvn -B -q -f ../../pom.xml -pl <module> -am verify -DskipTests
```

Only the lint, all modules, from the root. PMD reads the compiled classes, so compile the tests first
(`test-compile`):

```bash
mvn -ntp -q checkstyle:check@lint-checkstyle checkstyle:check@lint-checkstyle-all-sources pmd:check@lint-pmd
```

Reports land in `<module>/target/checkstyle-result.xml` and `target/pmd.xml`. To list every violation
without failing, add `-Dlint.failOnViolation=false`.
