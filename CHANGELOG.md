# Changelog

All notable changes to jmotif-gi are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).
Dates are those of the release tags. The entries before 2.0.0 summarize the release
history that the README held until December 2026.

## [Unreleased]

Master builds as `2.2.1-SNAPSHOT` until the next release, so a local `mvn install` of master
cannot be mistaken for the released 2.2.0 jar.

## [2.2.0] — 2026-12-07

### Results change
- **RePair rule intervals (GI-2):** under EXACT and MINDIST an occurrence covers every window
  its words stand for, as in Sequitur; since 0.1.0 it ended after the first window of its last
  word. `getRulePositionsByRuleNum` agrees with `updateRuleIntervals` at the series end (#35).
- **RePair rule yield (GI-28):** one higher for every rule, the number of terminals (#35).
- **RePair ties (GI-24):** of equally frequent digrams, RePair takes the one that occurs first,
  as saxpy 2.2.0 and jmotif-R 1.4.0 do; rule numbers, and often rules, change on most SAX
  strings (#35).
- **Sequitur occurrences (ruling 23):** a rule lists every position where it appears in the
  parse tree, copies inside other rules included, as RePair does, and no longer lists token 0
  where its words do not occur. On ecg0606 (window 150, PAA 6, alphabet 4, EXACT) the rules
  other than R0 have 310 occurrences, 311 with R0's; 2.1.1 had 262 (#39, #48).
  In the README table (window 150, PAA 6, alphabet 4, EXACT) this raises Sequitur's cov.dpth
  on all 16 series (ECG 0606 from 19.0 to 22.4) and, with jmotif-sax 2.1.0, max.freq on 3.
- **R0 (ruling 71):** both algorithms give R0 one occurrence at 0, one interval [0, n) and
  length n. Callers that sum intervals over all rules now count R0 for RePair too (#48).
- **Rule pruning (GI-6):** pruning stops when no rule covers a new point, then swaps one rule in
  for two or more when coverage stays the same; no step depends on hash order. Pruned sets
  change on fully covered series too, with the same coverage (#35, #36, #41).
- **Pruning examples,** with all the changes above: GrammarViz's `TestGrammarReductor` golden
  (`RulePruner.sample(100, 5, 4, SEQUITUR, EXACT, 0.01)` on ecg0606) keeps 5 rules, R0
  included, at cover 0.998695 (2.1.1: 8 at 1.0); nprs43 (RePair, window 100, PAA 4, alphabet 4,
  EXACT) keeps 18 rules and R0 at cover 0.99956 (2.1.1: 27 and R0 at 0.99978).
- **`RulePruner.sample`** computes `approxDist` with its threshold argument; it used 0.01.
  `RulePrunerPrinter` output is unchanged (GI-1, #34).
- **`RulePrunerPrinter -b` includes its maxima** (ruling 18): the default grid samples 240
  points, was 150, and the best parameters printed can differ. GrammarViz master already
  includes them, for GrammarViz 3.1.0 (#46).
- **jmotif-sax 2.1.0:** NaN values are filled by linear interpolation before SAX; the corrected
  standard deviation changes a letter in rare windows and gives middle letters to flat windows
  whose SD came out NaN; `approxDist` counts a window below the threshold as zeros (#49).
  The corrected standard deviation changes the SAX word of 81 of the 1.17 million windows in
  ECG 300, ECG 318, NPRS 43, NPRS 44 and TEK14, which moves the rule counts of those five
  series in the README table by up to 24.

### Now an error
- **Reserved tokens (rulings 69, 74):** `runSequitur`, `RePairFactory.buildGrammar` and
  `NewRepair.parse` throw `IllegalArgumentException` for a token that contains `R`, is an
  integer of 100000 or more, or contains `$` or `\`. SAX words are not affected (#48, #50).
- **Series and thresholds (jmotif-sax 2.1.0):** an infinite value, a series of NaN only and a
  threshold that is not finite and > 0 throw `IllegalArgumentException` in
  `series2SequiturRules` and `RulePruner.sample`; before, they ran (#49).
- **CLI arguments:** `TS2Grammar` (exit 1) and `RulePrunerPrinter` (exit 255) print one
  `Error:` line and write nothing for an unknown option, a missing `-d` or `-o`, a `--threshold`
  that is not finite and > 0, a bad `-w`, `-p`, `-a`, `-b` or `--subsample`, or a grid that
  samples no point. Before, they ignored it, ran with it or ended in a stack trace (#40, #43,
  #45, #46, #47, #51).
- **CLI data errors:** an unreadable input, an unwritable output, an empty series, a window or
  grid longer than the series or the subsample, and a series of NaN only or with an infinite
  value give one `Error:` line, the same exit codes and no output. In 2.1.1 they ended in a
  stack trace (`TS2Grammar` too, on a series shorter than the window) or exited 0 (#46, #47).
- **No arguments:** both CLIs print an `Error:` line naming `-d` and `-o`, then the usage, and
  exit 1 and 255 (2.1.1: 10 and 0); `--help` exits 0 (#47, #51).

### Interface changes
- **`RulePrunerFactory.performPruning`** returns new records and leaves the caller's grammar
  unchanged (ruling 70, #48).
- **New:** `GIUtils.toTimeSeriesInterval`, `countWords` and `checkTokens`, the
  `GrammarRuleRecord` copy constructor, and `RepairDigramRecord`'s three-argument constructor
  and `getFirstOccurrence()`; `SAXRule.addIndex` is deprecated (#35, #48).
- **Command lines:** `-d` and `-o` are required; an argument that starts with `@` is taken
  literally; `--help` and `-h` print the usage and exit 0 (#43, #46).
- **`TS2Grammar` output:** the minima in the summary lines are the smallest values (were 0),
  and the first rule marker reads `/// R0` (was `#/// R0`) (#47).
- **Logback is optional:** dependents no longer inherit it; one with no SLF4J provider of its
  own gets SLF4J's no-op logger (GI-19, #34).
- **`net.seninp.gi.tinker`** moved to the test sources (ruling 78, #51).

### Fixes
- **`RulePruningAlgorithm.removeOverlappingRules`:** a dead check, there since 1.0.1, is
  removed; results are unchanged (#39).
- **`RulePrunerPrinter -b`:** a step past `Integer.MAX_VALUE` no longer wraps the loop counter
  (#46); the output is written once the grid is sampled, so a failed run leaves none (#47).

### Other
- **Jars:** the jar holds `META-INF/LICENSE` (the file is now `LICENSE`, was `LICENSE.txt`) and
  no longer `simplelogger.properties` or the tinker tools. The `-Psingle` jar logs INFO on
  stderr; 2.1.1's jar with Logback's default configuration printed 300 DEBUG and INFO lines on
  stdout for `RulePrunerPrinter`'s default grid on ecg0606 (#34, #47, #51).
- **R0 without a series** (`toGrammarRulesData` before `buildIntervals` or
  `updateRuleIntervals`) keeps each algorithm's old sentinel: RePair mean length -1 and min-max
  "-1 - -1", Sequitur null and "0 - 0". The Javadoc says so (#51).
- **Input lines that do not parse** (`nan`, `NA`, blank lines, text) are still skipped by
  jmotif-sax 2.1.0's reader, so later positions shift; only `NaN` keeps its place (ruling 77).
- **Build:** a javadoc error fails the release build (#47); CI resolves the pinned jmotif-sax
  from Maven Central instead of installing SAX master (GI-7, #34).
- **README:** the Sequitur and RePair table is regenerated with this release (#35, #39, #48, #49).
- **Version:** 2.2.0. Between 2.1.1 and this release master was `2.1.2-SNAPSHOT`, then
  `2.2.0-SNAPSHOT`; before, it carried the released `2.1.1` (#34, #35).

Audit evidence, with numbers and reproductions: <https://github.com/jMotif/GI/blob/master/notes/audit-2026-12.md>

## [2.1.1] — 2026-12-04

### Changed
- **Dependencies:** SLF4J 2.0.9 → 2.0.20, Logback 1.3.14 → 1.6.8 (runtime scope),
  JCommander 1.78 → 1.82, jmotif-sax 2.0.2 → 2.0.3 (HOT-SAX and brute-force discord search
  consider the last window; HOT-SAX about 3× faster with the same results).
- **`GIAlgorithm.toString()`** returns "RePair" (was "Re-Pair"), the spelling used across the
  stack; it is what GrammarViz's CLI lists under `-g`. `fromValue` still accepts "re-pair".
- **Build:** Maven plugins updated (compiler 3.16.0, surefire 3.6.1, javadoc 3.12.0,
  JaCoCo 0.8.16, PMD plugin 3.28.0, SpotBugs plugin 4.10.5.0, Central publishing 0.12.0).
- **Code:** PMD 7.17 findings cleared with no change in behaviour: `NewRepair` and the
  `tinker` tools time with `System.currentTimeMillis()` instead of `Date`, and `SAXMotif`
  documents why it orders by length but keeps identity `equals()`.
- **Tinker:** `AlgoSpeedTester` reads its input file from `-Dinput=<file>` instead of a
  hard-coded local path.
- **CI and publishing:** Dependabot, a repo-hygiene workflow, updated GitHub Actions and
  fewer macOS jobs; the publish workflow also deploys to GitHub Packages and can re-publish
  an existing tag. Eclipse project files removed.

## [2.1.0] — 2026-12-02

### Changed (breaking for Sequitur API consumers, hence the minor bump)
- **Sequitur de-staticised.** All formerly JVM-global state (`SAXSymbol.theDigrams`,
  `SAXSymbol.theSubstituteTable`, `SAXRule.numRules`, `SAXRule.theRules`,
  `SAXRule.arrRuleRecords`) now lives in a per-inference **`SequiturGrammar`** context,
  allocated by `new SAXRule()` and threaded to every symbol/rule of that grammar — the same
  design `RePairGrammar` uses. One inference per grammar object; concurrent inferences are
  fully isolated (verified by `TestSequiturConcurrency`: 48 parallel runs byte-identical to
  sequential). Grammar output is **byte-identical** to 2.0.2 — pinned by
  `TestSequiturPinnedBehavior` and the jmotif-conformance `sequitur_*` cases.
  - API deltas: `SAXRule.printRules()` is now an **instance** method; the public field
    `SAXSymbol.theSubstituteTable` is **removed** (was only ever cleared, never read);
    `SAXRule.reset()` is a deprecated no-op (state is born-fresh per grammar).
  - `MovieMaker`-style incremental use (`new SAXRule()` + `insertAfter`/`check` per token)
    now works correctly without any reset call, and multiple streams can run at once.

### Added
- **`TestSequiturPinnedBehavior`** — 11 tests pinning current Sequitur output ahead of the
  planned de-static refactor: degenerate inputs (empty/blank/null/single-token), overlapping
  digrams (`a a a` vs `a a a a`), rule utility, occurrence retention under rule absorption
  (the `SAXNonTerminal.cleanUp()` TODO behavior RRA depends on), decompression round-trip on
  a real SAX string, and repeated-run determinism.
- **`TestSequiturConcurrency`** — parallel-inference isolation proof (the refactor's goal).

### Changed
- **Dependencies:** `com.apporiented:hierarchical-clustering` 1.1.0 replaced by the
  maintained drop-in fork **`net.seninp:hierarchical-clustering` 2.0.0** (same Java packages).
  jmotif-sax 2.0.1 → 2.0.2.
- **CI:** removed the source-install of jmotif-sax — the pom's pinned version resolves
  from Maven Central, so the source-built jar was never used (CI silently tested against
  different dependency code than local builds). *Correction:* the source-built jar was used.
  From 2026-07-09 until jmotif-sax master moved to 2.0.2 on 07-22, the install carried the
  pinned version 2.0.1, and the build job tested against it. The step was removed from the
  build job only; the quality job kept it until GI-7 (see 2.2.0).
- **CI:** dropped the SonarCloud job and pom properties (stale token failed every run).

## [2.0.2] — 2026-07-22

Maintenance and quality release on top of **2.0.1**. No public API changes.

### Changed
- **Build:** added a **PMD + SpotBugs** quality gate (`-Pquality`); fixed resource leaks
  and a null-close bug surfaced by the gate.
- **Logging:** route swallowed `CloneNotSupportedException` to SLF4J; remove stray/dead
  debug prints. Note: `RePairGrammar.toGrammarRules()` now includes the `R0 -> ...` line
  in its return value instead of printing it to stdout — callers parsing that string see
  an extra first line (`toGrammarRulesData()` consumers are unaffected).

### Fixed
- **RePair** no longer crashes on empty, blank, or null input; **Sequitur** state is
  reset between runs.

### Docs
- README badge URLs updated (Maven Central, GitHub Actions CI, Codecov).

## [2.0.1] — 2026-07-09

Stack alignment release: depends on **jmotif-sax 2.0.1**; SLF4J **2.0.9** and Logback
**1.3.14** (addresses Dependabot serialization advisory on Logback 1.2.x). Published to
Maven Central.

- Maven dependency scopes tightened (JUnit test-only, Logback runtime); JaCoCo upgraded to
  0.8.15.
- CI runs a Java 21/25 matrix; Codecov upload gated to the Java 21 leg.
- RePair paper golden test aligned with jmotif-R/saxpy (`xxx` token, `R4 xxx R4`).

## [2.0.0] — 2026-06-28

First release of the aligned 2.x line. See git tag `jmotif-gi-2.0.0` and
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) RePair golden tests.

- **The build now targets Java 21** (was Java 8); depends on **jmotif-sax 2.0.0**.

(This entry was dated 2026-06-30, the day the GitHub release page was created; the tag
and the Maven Central upload are dated 2026-06-28.)

## [1.1.0] — 2021-12-28

- Maintenance release: depends on jmotif-sax 1.2.0; SLF4J 1.7.32, Logback 1.2.10,
  JUnit 4.13.2, JCommander 1.78.
- CI moved from Travis CI to GitHub Actions; deprecated API calls replaced.

## [1.0.1] — 2017-03-28

- Optimized rule pruning algorithm.
- `GrammarRules`, `GrammarRuleRecord`, and `RuleInterval` implement `Serializable`.

## [1.0.0] — 2016-08-31

- More tests; released with [GrammarViz 3.0](https://github.com/GrammarViz2/grammarviz2_src).

## [0.9.1] — 2016-08-08

- Depends on jmotif-sax 1.0.8.

## [0.9.0] — 2016-03-10

- RePair refactored and the old implementation phased out (the parallel version is kept
  under the tag `old_repair`); fixed a priority-queue bug; more tests.

## [0.8.6] — 2015-11-24

- Pre-1.0 release: grammar statistics and coverage functions.

## [0.1.0 – 0.8.5] — 2015-06-17 to 2015-11-04

- Initial development and the lifecycle of the parallel RePair implementation.
- Tags: 0.1.0 (2015-06-17), 0.2.0 (2015-06-21), 0.3.0 (2015-06-23), 0.4.0 (2015-08-08),
  0.5.0 (2015-09-02), 0.6.0 (2015-09-03), 0.7.0 (2015-09-04), 0.8.0 (2015-09-11),
  0.8.1 (2015-09-23), 0.8.2 (2015-10-12), 0.8.3 (2015-10-29), 0.8.4 (2015-10-30),
  0.8.5 (2015-11-04). The tag `GI-0.0.1` (2015-06-17) predates the `jmotif-gi-` tag names
  and was not published to Maven Central.
