# Changelog

All notable changes to jmotif-gi are documented here.
This project adheres to [Semantic Versioning](https://semver.org/).
Dates are those of the release tags. The entries before 2.0.0 summarize the release
history kept in the README.

## [Unreleased] — 2.2.0

The next release is 2.2.0: the first six entries change results. RePair grammars, rule
intervals and yields and Sequitur rule occurrences differ from 2.1.1, and so do results built
on them, such as pruned rule sets. `RulePrunerPrinter`'s `-b` grid now includes its maxima
(under Changed), so it samples more points.

### Changed results
- **RePair rule intervals under EXACT and MINDIST (GI-2):** since the first release (0.0.1,
  2015; the method was then the static `RePairRule.buildIntervals`),
  `RePairGrammar.buildIntervals` ended each rule occurrence after the first window of its last
  SAX word. With numerosity reduction a kept word stands for every window up to the
  next kept word, so each occurrence lost up to that run length minus one points at its end.
  Sequitur's `updateRuleIntervals` was right. Both now build intervals with one method,
  `GIUtils.toTimeSeriesInterval`: an occurrence covers every window its words stand for;
  positions are 0-based, the end is exclusive and at most the series length, as `RuleInterval`
  now documents. In the audit's example (n 20, w 4, words at 0, 3, 5, 9, 12 = `a b a b c`),
  RePair gave `a b` the intervals [0, 7) and [5, 13); it now gives [0, 8) and [5, 15), as
  Sequitur does. **Results change** for RePair with EXACT or MINDIST, the GrammarViz GUI
  default: intervals are longer, so the rule density curve, zero-coverage (anomaly) intervals
  and pruning move. Pruned sets can change a lot: on nprs43 (RePair, window 100, PAA 4,
  alphabet 4, EXACT) the 2.1.1 pruning loop keeps 67 rules instead of 27, because the longer
  intervals cover the whole series (0.9998 before, 1.0 now) and the loop then stops before the
  zero-gain steps that used to drop rules; with the GI-6 swap step below, 17 rules remain.
  With NONE nothing changes. Sequitur's `updateRuleIntervals` is unchanged.
- **`SequiturFactory.getRulePositionsByRuleNum` at the series end (GI-2):** since 0.0.1, an
  occurrence that ends with the last SAX word ended at `length - 1`, where
  `updateRuleIntervals` uses `length`. It now uses the same method, so the two agree.
- **Rule yield (GI-28):** since 0.0.1, `GrammarRuleRecord.getRuleYield()` was the number of
  terminals for Sequitur rules and one less for RePair rules: RePair counted the spaces of an
  expanded string that has no trailing space. Both now count terminals by splitting the
  string (`GIUtils.countWords`). **Results change** for RePair: every rule's yield is one
  higher, and GrammarViz's YIELD coverage view and rule-marker shading change for RePair.
  Sequitur yields are unchanged. The expanded strings keep their formats (Sequitur's end with
  a space, RePair's do not), as `getExpandedRuleString` now documents.
- **RePair frequency ties (GI-24, #33):** when several digrams shared the highest frequency,
  RePair took one in `HashMap` and `HashSet` iteration order, at least since `NewRepair` in
  0.9.0 (2016); the bucketed queue of 2.0.0 kept that order. It now takes the digram whose
  leftmost occurrence in the current string comes first: `RepairPriorityQueue` orders digrams
  by frequency, then leftmost occurrence, and each frequency update carries the new leftmost
  occurrence. saxpy (seninp/saxpy#30) and jmotif-R (jMotif/jmotif-R#54) use the same rule.
  On 503 strings (200 random token strings, 300 SAX strings of seeded random walks, two of
  ecg0606, and the jmotif-conformance seed-152 string), Java and saxpy#30 now build the same
  grammar (R0, and each rule's number, expansion and occurrences) on all 503; before, on all
  82 strings without a tie and 31 of the 421 with one. **Results change** on any input with a
  tie, which is most SAX strings: rule numbering, and often the rules themselves. The README's
  RePair example now gives R1 `abc abc` (was `cba cba`), with the same R0 `R4 xxx R4`. For
  jmotif-conformance `rra_rw300_seed152_exact_tail` (window 30, PAA 4, alphabet 4, EXACT),
  `abcd accd` becomes R1, at tokens 38, 66, 68 and 92, where GrammarViz 3.0.7 takes
  `aacd abcd`. `RepairDigramRecord` gains a three-argument constructor and
  `getFirstOccurrence()`; the two-argument constructor sets the leftmost occurrence to 0.
- **Sequitur occurrences at token 0 (#37):** since the first release (0.0.1, 2015), a
  Sequitur rule could list token 0 as an occurrence where its words do not occur.
  `SAXNonTerminal.clone()` did not copy the symbol's input position, so a non-terminal copied
  into a new rule's body had position 0; when a digram starting with that copy was replaced by
  a rule, Sequitur recorded 0 as the rule's occurrence. The copy now keeps its position. On 183
  SAX strings (ecg0606 at window 60, 100 and 150, PAA 3 to 6, alphabet 3 to 5; 13 more series
  of the README table at window 150, PAA 6, alphabet 4; 12 seeded random walks; each with
  EXACT, NONE and MINDIST), 961 of 36,004 rules recorded 0 this way, and in 949 of them the
  words do not occur at token 0. Each of the 961 now lists the position of a real occurrence
  instead, so occurrence counts are unchanged, and every listed occurrence starts the rule's
  words. **Results change** for Sequitur: those rules lose an interval at the series start and
  gain the right one, so coverage at the start of the series can drop (36 of the 183 cases;
  ecg0606 window 60, PAA 4, alphabet 5, MINDIST from 1.0 to 0.9887), and with the 2.1.1
  pruning loop pruned rule sets change in 78 cases. On GrammarViz's `TestGrammarReductor`
  golden (`RulePruner.sample(100, 5, 4, SEQUITUR, EXACT, 0.01)` on ecg0606) the grammar keeps
  70 rules, but 7 remain after pruning (was 8, R0 included; 6 with GI-6 below) and coverage is
  0.99870 (was 1.0): points 0 to 2 belong to no rule. In the README table, Insect's Sequitur
  cov.dpth is 17.2 (was 17.1). RePair is unchanged.
- **Rule pruning (GI-6):** since 0.4.0 (2015), the greedy loop in `RulePruningAlgorithm` took
  the best remaining rule even when it covered no new point. On a series the rules do not cover
  completely, it therefore ran once per rule, and a zero-gain rule that covered several chosen
  rules swapped them out, in hash order. On fully covered series the loop stopped early and no
  swap happened. Pruning now stops when no rule covers a new point; ties in the cover delta go
  to the lowest rule number, as before. It checks the chosen rules for redundancy in ascending
  rule number, not in hash order. It then runs an explicit swap step: unchosen rules in
  ascending rule number; a rule is swapped in when two or more chosen rules can go without
  losing coverage, those dropped in ascending order of the points they cover, ties to the lower
  rule number; after a swap the pass goes on with the next rule, and passes repeat until one
  makes no swap. The class Javadoc states the objective: the coverage of the greedy cover, with
  as few rules as this heuristic finds.
  **Results change, on fully covered series too.** On 56 grammars of this release (ecg0606,
  TEK14, nprs43 and ten random walks; Sequitur and RePair; EXACT and NONE), compared with the
  2.1.1 loop on the same grammars, the pruned sets cover the same points in all 56. They hold
  fewer rules in 32, the same number in 19 (the same rules in 4 of them), and one more in 5;
  768 rules in all became 571. 14 of the 16 fully covered cases change, for example ecg0606
  with Sequitur, window 100, PAA 4, alphabet 4, NONE: R1, R46, R75, R178 become R1, R78, R178.
  On 1,500 grammars of random walks (EXACT, NONE and MINDIST), coverage is the same in all;
  287 sets are smaller, 1,184 the same size and 29 larger by one or two rules, and 13,669
  rules in all became 12,508. GrammarViz's `TestGrammarReductor` golden (`RulePruner.sample`
  on ecg0606, Sequitur, window 100, PAA 5, alphabet 4, EXACT: 70 rules) keeps 6 rules after
  pruning, R0 included (7 with the 2.1.1 loop on the #37 grammar above, 8 in 2.1.1), and
  covers 0.99870 of the series, as all its rules do. With RePair the same call keeps 5 of 81
  rules, as the 2.1.1 loop does. GrammarViz's parameter sampler, RRAPRUNED and the
  `TS2SequiturGrammar` CLI prune with this class.

### Results change (library, rulings 23 and 71)
- **Sequitur occurrences come from the parse tree (ruling 23, GI-A2-01, #48):** a rule used inside
  another rule now lists an occurrence in every copy of that rule, as RePair does. Before (2.1.1
  too), it listed only the copies replaced while the rule formed: `a a b a a b a a` gave
  R2 = `a a` at [3, 6], now [0, 3, 6]. Rule strings are unchanged; rules gain occurrences
  and intervals, so coverage, the rule density curve, RRA candidates and pruned sets change. On
  ecg0606 at the README settings (window 150, PAA 6, alphabet 4, EXACT) Sequitur has 310
  occurrences and intervals (was 262), cov.dpth 22.4 (was 19.0), max.freq 12 (was 11), and
  pruning keeps 5 rules (was 6, R0 included) with the same cover. RePair is unchanged.
- **R0 (ruling 71, GI-A2-12, #48):** both algorithms give R0 one occurrence at 0, one interval
  [0, n) and lengths n. Before, Sequitur's R0 had no occurrences, and RePair's R0 no interval
  and lengths -1 (still -1 when `buildIntervals` is not called).

### Now an error (library, ruling 69)
- **Reserved tokens (GI-A2-08, #48):** `SequiturFactory.runSequitur`, `RePairFactory.buildGrammar`
  and `NewRepair.parse` throw IllegalArgumentException, naming the token and its position, for
  a token that contains `R` anywhere (ruling 74, #50), is an integer of 100000 or more, or contains
  `$` or `\`. Before, such tokens were read as rules or broke the expansion: `a b a b R1 R1`
  expanded to `a b a b a b a b`, and `xR1` to `xa b`. SAX words are not affected.

### Interface changes (library, rulings 23, 69 and 70)
- **Pruning leaves its input alone (ruling 70, GI-A2-09, #48):** `RulePrunerFactory.performPruning`
  returns new records and no longer writes the pruned rule strings into the caller's grammar
  (on ecg0606, Sequitur, window 100, PAA 5, alphabet 4, EXACT, the input's grammar size went
  from 1,775 to 4,117 bytes). The pruned rules are the same.
- New `GrammarRuleRecord(GrammarRuleRecord)` copy constructor and `GIUtils.checkTokens`;
  `SAXRule.addIndex` is deprecated, since occurrences no longer come from it.

### Unchanged, now tested
- **RePair substitution order (GI-26):** Java replaces a digram's occurrences left to right,
  so `a a a` gives R0 `R1 a` with R1 at 0. saxpy and jmotif-R did the opposite and now follow
  Java. `TestRePairOrder` pins it.
- **Rule pruning (GI-6 follow-up):** tests and Javadoc only, no result changes. Rules dropped
  earlier, by the greedy step or by a swap, stay swap candidates; greedy ties are ties of the
  computed double; the swap drops rules in ascending order of the sum of their interval
  lengths. Three `TestRulePruningSwap` tests pin the first (one for each way a rule is dropped)
  and the last. The class Javadoc states the cover delta: with n new and o already covered
  points, both counted per interval, and L the expanded rule string's length plus the number
  of intervals, the delta is n/L with no overlap and (n/(n+o))/L with one.

### Changed
- **`RulePrunerPrinter -b` maxima are inclusive (GV-3):** since the CLI was added (630eb0b,
  0.4.0), each grid loop stopped before its maximum: `-b "10 20 10 2 4 2 3 4 1"` sampled
  window 10, PAA 2 and alphabet 3 only, in 0.4.0 and 2.1.1 alike. A grid now visits min,
  min + step, and so on up to the largest value that does not exceed the maximum, so a maximum
  that a step reaches adds one value on its axis. That grid now samples 8 points (windows 10
  and 20, PAA 2 and 4, alphabet 3 and 4), and the default `10 100 10 10 50 10 2 12 2` samples
  240 points instead of 150 (window 100, PAA 50 and alphabet 12 are added). A minimum equal to
  its maximum is a range of one value: `100 100 10 4 4 1 4 4 1` samples window 100, PAA 4 and
  alphabet 4, where the check below rejected it as empty. The alphabet check counts the
  maximum, so `2 21 1` now fails (`the grid visits alphabet sizes 2..21, ...`) where it
  visited 2 to 20. A grid whose maxima no step reaches, such as `10 95 30 2 9 3 2 9 3`, samples
  the same points as before; in 22 such runs the output file, stderr and exit code were
  byte-identical, and stdout too apart from log timestamps. The loop counters are now `long`.
  Before, a step that took an `int` counter past `Integer.MAX_VALUE` wrapped it to a negative
  value, and the loop went on: `-b "10 2147483647 2147483647 2 4 2 3 4 1"` sampled windows 10,
  8, 6, 4 and 2 and exited 0 (0.4.0, 0.9.0 and 2.1.1), and `-b "10 20 10 2 4 2 3 2147483647
  2147483647"` reached a negative alphabet size and ended in `SAXException: Invalid alphabet
  size`, exit 255 (2.1.1). The first now samples window 10 only, and the second alphabet 3
  only. **Results change:** the output file has more rows, and the best parameters printed can
  differ. GrammarViz's RRASAMPLED and EXPERIMENT grids are to take the same rule in GrammarViz
  3.1.0; its master still stops before the maxima.

### Fixed
- **Dead check in `RulePruningAlgorithm.removeOverlappingRules` (#38):** since 0.8.3 the loop
  kept an interval counter that started at 0 and went negative at the first rule, so its
  `== 0` test could fire only for a rule with no intervals, which jmotif-gi never builds. The
  counter and the test are removed. Results are unchanged: pruned sets and their coverage are
  identical on the 183 Sequitur grammars above, with and without the #37 fix, and on the
  GrammarViz golden.
- **`RulePruner.sample` approximation distance (GI-1):** since 0.9.0, `sample` discretized
  the series with its `nThreshold` argument but computed `approxDist` with the CLI's static
  `RulePrunerParameters.SAX_NORM_THRESHOLD` (0.01). Callers passing another threshold got
  the distance at 0.01: GrammarViz's GUI sampler passes its session default 0.05,
  `GrammarVizAnomaly` its `--threshold`, and the tinker tool `PaperWindowSampler` 0.001.
  `sample` now uses `nThreshold` for both. **Results change:** `SampledPoint.getApproxDist()`,
  and so its `toString()` and `toLogString()`, for any threshold other than 0.01. On ecg0606,
  TEK14 and nprs43 at 0.05 (window 60-150, PAA 4-6, alphabet 3-4, both algorithms), 32 of 72
  points changed, by up to 7.2%. Grammar size, pruning, coverage and reduction do not depend
  on `approxDist` and are unchanged. `RulePrunerPrinter` passes the same static field that
  `sample` used, so its output is unchanged at every threshold.
- **Logging binding passed to consumers (GI-19):** releases 0.8.6 and earlier and 1.1.0 to
  2.1.1 declared `logback-classic` (compile scope up to 2.0.0, runtime from 2.0.1; 0.9.0 to
  1.0.1 declared none), so Maven passed it on and every application that depends on
  jmotif-gi got Logback as an SLF4J provider; with another provider on the classpath, SLF4J
  warns and picks one of them. It is now `optional`: tests and the `-P single` jar keep it, and
  consumers no longer inherit it. An application that relied on the inherited binding and
  declares none of its own now gets SLF4J's no-op logger and a warning. GrammarViz declares
  Logback itself and is not affected.
- **Stale SimpleLogger configuration (GI-19):** the jar shipped `simplelogger.properties`
  since 0.9.0, although jmotif-gi has no SimpleLogger binding; its comments named
  jmotif-sax test classes. It is removed. The `-P single` jar carries none either: jmotif-sax
  2.1.0 ships none (audit SAX-23), and the jar's assembly leaves out any copy (#47).
- **CLI `--threshold` must be > 0:** since the option was added, `RulePrunerPrinter` in 0.4.0
  (July 2015) and `TS2Grammar` in 0.8.3 (October 2015), both CLIs accepted any
  z-normalization threshold. At 0, a negative value or NaN, jmotif-sax 2.0.3 divides a flat
  window by its standard deviation of 0 and maps the NaN values to the letter `a`: on ecg0606
  with 200 points of 0.5 inserted at 1000 (window 100, PAA 4, alphabet 4) the window at 1050
  became `aaaa` instead of `cccc`, and `RulePrunerPrinter` reported an approximation distance
  of NaN at 0 and -0.01 and 4.40 at NaN, where 0.01 gives 0.666. Both CLIs exited 0 with no
  warning. Both now stop while parsing the arguments, print
  `normalization threshold must be finite and > 0, got 0.0` (the value given) without a stack
  trace,
  and exit non-zero: `TS2Grammar` 1, `RulePrunerPrinter` 255, the codes their other parsing
  errors use. Their other parsing errors, such as `--threshold abc`, now also print only the
  message (`"--threshold": couldn't convert "abc" to a double`), with the same codes.
  `+Infinity` was still accepted by this change; it is now rejected too (below). Passing 0 now
  fails; the default 0.01 is unchanged.
  `TestThresholdParameter` checks the parameter classes and `TestCliThresholdExit` runs each
  CLI in a child JVM and checks its stderr and exit code. The library methods that take a
  threshold (`SequiturFactory.series2SAXSequitur`, `RulePruner.sample`) pass it to jmotif-sax
  unchecked, as before. The check matches jmotif-sax's pending rule (jMotif/SAX#46).
- **CLI unknown options, `-b`, `--subsample` and `--help`:** JCommander put every argument the
  CLIs did not recognise into an unused list, and the CLI ran on its defaults with exit 0. A
  stray word has been ignored since the CLIs were added (`RulePrunerPrinter` 0.4.0,
  `TS2Grammar` 0.8.3). An unknown option such as `--bogus 5` or `--threshold=0.5` (JCommander
  reads only `--threshold 0.5`), and `--help`, have been ignored since 1.1.0, which moved from
  JCommander 1.58 to 1.78; JCommander 1.48 (up to 1.0.0) and 1.58 (1.0.1) rejected them with
  `ParameterException: Unknown option` and a stack trace (`TS2Grammar` exit 1,
  `RulePrunerPrinter` 255). An ignored `--help` let a command line with `-d` and `-o` run;
  without one of them the run failed with a `NullPointerException`. `RulePrunerPrinter` read
  `-b` only when it reached the grid: fewer than 9 values or a non-integer ended in a stack
  trace (exit 255), 10 or more values ran on the first 9, a step of 0 never ended, and a
  minimum above its maximum or an alphabet size outside 2..20 wrote part of the output file
  before the stack trace. `--subsample 2` ran on the series padded with zeros (exit 0), and
  `--subsample` 0 or below ended in a stack trace. Both CLIs now stop while parsing the
  arguments and print one line without a stack trace, such as
  `unknown option: --bogus`, `unexpected argument: stray`,
  `the window step must be positive, got 0: "10 100 0 10 50 10 2 12 2"` or
  `--subsample must be a fraction in (0, 1], got 2.0`, and exit with the codes of their other
  parsing errors (`TS2Grammar` 1, `RulePrunerPrinter` 255). The `-b` and `--subsample` checks
  and messages are GrammarViz's; the grid maxima stayed exclusive in this change (they are
  inclusive now, under Changed). `--help` and `-h` print the
  usage and exit 0. Valid command lines give the same output as before.
  `TestOptionParameters` checks the parameter classes and `TestCliOptionsExit` runs each CLI
  in a child JVM.
- **CLI `-b` grids that visit no point or bad sizes, and `--subsample` that keeps no point:**
  the `-b` check above still let through grids that `RulePrunerPrinter` cannot sample. Its grid
  has had no lower bounds since the first working parser (9e2d8d6, 0.4.0; 630eb0b had a stub).
  On master before this change: a minimum equal to its maximum (the maxima are exclusive, so the
  grid is empty) wrote the header and ended in an `IndexOutOfBoundsException`, exit 255. The
  exception dates from 0.5.0 (266dd59), but 0.5.0 to 0.8.4 wrote no output file, so the header
  came first only from 0.8.5; 0.4.0 wrote the header only and exited 0. (Corrected 2026-12-05:
  this entry said the header was written from 0.5.0.) Such a range on the alphabet axis was not
  checked against 2..20 either; a PAA minimum of 0 ended in an `ArrayIndexOutOfBoundsException`
  and a negative one in a `NegativeArraySizeException`, after writing the header; a window
  minimum of 1 or below ran and wrote results (`-b "1 130 10 1 5 1 4 5 1"` wrote the header and
  49 rows, exit 0). A `--subsample` that keeps no point of the series (`--subsample 1e-9`, or
  `1e-4` on the 2,299-point ecg0606) has run on an empty series since the option was added
  (0.4.0, 11677b4): up to 0.9.0 it wrote rows of NaN and exited 0, and from 0.9.1, which pins
  jmotif-sax 1.0.8 and its window-length check, it ended in a `SAXException` stack trace, exit
  255. `RulePrunerPrinter` now stops with one line and exit 255, and writes no output: while
  parsing, `the window minimum 100 equals its maximum, which is exclusive, so the grid is
  empty: "100 100 10 4 5 1 4 5 1"`, `the PAA minimum must be at least 1, got 0: "..."` or
  `the window minimum must be at least 2, got 1: "..."`; and after reading the data, before
  any work, `--subsample 1.0E-9 keeps 0 of the 2299 points` (the parameter summary still comes
  first on stderr). Negative minima fall under these bounds. A grid whose every PAA size
  exceeds every window size still writes the header and fails, and a subsample shorter than
  the window still ends in a `SAXException`. Valid command lines give the same output as
  before. `TestOptionParameters.badGridIsRejected` and `TestCliOptionsExit` cover the cases;
  the GI#44 test that pinned the min = max behaviour now expects the rejection. *Superseded in
  part:* with inclusive maxima (under Changed) a minimum equal to its maximum samples one value,
  so the `equals its maximum` message is gone, and the two cases this entry left open are now
  rejected (the next two entries).
- **CLI `-b` grids in which every PAA size exceeds every window size:** the grid skips a PAA
  size larger than the window, so such a grid samples no point. Since 0.5.0 (266dd59)
  `RulePrunerPrinter` ended in an `IndexOutOfBoundsException`, exit 255, without an output
  file in 0.5.0 to 0.8.4 and after writing the header from 0.8.5; 0.4.0 wrote the header only
  and exited 0. It now stops while parsing, before reading the
  data, prints `the PAA minimum 30 exceeds the largest window size 20, so the grid samples no
  point: "10 20 10 30 40 10 2 5 1"`, exits 255 and writes no output. The largest window size
  is the last one the grid visits, its maximum included.
- **CLI `-b` windows longer than the series or the subsample:** since the CLI was added,
  `RulePrunerPrinter` sampled every grid window, even one longer than the series or than the
  points `--subsample` keeps. With `-b "500 600 100 4 5 1 3 4 1" --subsample 0.1` on ecg0606
  (230 points), 0.4.0 and 0.9.0 wrote a row for window 500 and exited 0 (0.9.0's row has an
  approximation distance of NaN and coverage 0). 0.9.1, which pins jmotif-sax 1.0.8 and its
  window-length check, and every later release ended in a `SAXException` stack trace, exit
  255; up to 2.0.1 the output file was left empty, and from 2.0.2 it holds the header. Once
  the data is read, before any work, the CLI now checks the
  largest window the grid visits against the sample, the whole series without
  `--subsample`, and stops with GrammarViz's message (`GrammarVizAnomaly`'s RRASAMPLED and
  EXPERIMENT): `the grid visits window sizes up to 2400, which exceeds the series length
  2299`, or `the grid visits window sizes up to 600, which exceeds the 575 points
  --subsample 0.25 keeps of 2299` (`1 point` for one). It exits 255 and writes no output; the
  parameter summary still comes first on stderr. A window as long as the sample is accepted.
  An empty data file now stops at the same point with `the series is empty`, exit 255 and no
  output, with or without `--subsample`. Before, 0.9.1 and later releases ended in the same
  `SAXException` stack trace, and 0.4.0 and 0.8.5 to 0.9.0 sampled the empty series and
  exited 0.
- **CLI `-d` and `-o` are required:** in every release with these CLIs (`RulePrunerPrinter`
  from 0.4.0, `TS2Grammar` from 0.8.3), a command line without `-d` ended in a
  `NullPointerException` stack trace (`RulePrunerPrinter` exit 255, `TS2Grammar` 1), and so
  did `TS2Grammar` without `-o`, after reading the data and inferring the grammar.
  `RulePrunerPrinter` without `-o` ended the same way in 0.4.0 and from 0.8.5. In 0.5.0 to
  0.8.4 it wrote no output file at all: 0ef2222 (first in 0.5.0) commented the writer out and
  ed22e3f (first in 0.8.5) restored it. Without `-o`, 0.5.0 and 0.8.0 to 0.8.3 sampled the
  grid, printed the best parameters and exited 0; 0.6.0, 0.7.0 and 0.8.4 failed on the grids
  tried, with or without `-o`, for other reasons. Both options are now
  `required = true`, so the CLIs stop while parsing and print JCommander's line, such as
  `The following option is required: [--data_out | -o]` or `The following options are
  required: [--data | -d], [--out | -o]`, with exit 1 (`TS2Grammar`) or 255
  (`RulePrunerPrinter`). `--help` works without them; its usage text marks them with `*`.
- **CLI arguments that start with @:** JCommander reads an argument that starts with `@` as
  a file of further arguments, and both CLIs left that on in every release: `-d @ecg.txt`
  looked for a file `ecg.txt` and ended in `ParameterException: Could not read file ecg.txt`
  with a stack trace (0.4.0, 0.8.3 and 2.1.1; exit 255 and 1). Both CLIs now build their
  parser with `expandAtSign(false)`, so such an argument is taken as it is: `-d @ecg.txt`
  reads the file `@ecg.txt`. A command line that kept its arguments in an @ file must now
  give them directly.
- **CLI `--threshold` must be finite:** since the option was added (`RulePrunerPrinter` 0.4.0,
  `TS2Grammar` 0.8.3), both CLIs accepted `--threshold Infinity`. Every window's standard
  deviation is then below the threshold, so every window normalizes to zeros and every SAX
  word is the same: on ecg0606 at the `TS2Grammar` defaults (window 30, PAA 6, alphabet 4),
  2.1.1 wrote a grammar of `cccccc` words (0.8.3 of `aaaaaa` words), with exit 0. Both CLIs now
  reject it while parsing with the message and exit code they give 0:
  `normalization threshold must be finite and > 0, got Infinity`, exit 1 (`TS2Grammar`) or 255
  (`RulePrunerPrinter`). `-Infinity` was already rejected. The message for every rejected
  value (0, negative, NaN, +Infinity) now says "finite and > 0", as in jmotif-R; no release
  printed the earlier text, `must be > 0`, which came with the check above and is not in the
  2.1.1 jar. The library methods that take a
  threshold pass it to jmotif-sax unchecked, as before.
- **CLI tests left a child JVM running:** when the test's own timeout interrupted `waitFor`,
  `TestCliOptionsExit` and `TestCliThresholdExit` returned without stopping the child, which
  could keep running after the build. They now destroy it then, and when `waitFor` times out.

### jmotif-sax 2.1.0
- **Dependency:** jmotif-sax 2.0.3 → 2.1.0 (#49). Its changes reach GI through
  `SequiturFactory.series2SequiturRules`, `RulePruner.sample`, `TS2Grammar` and
  `RulePrunerPrinter`. GI declares JCommander 1.82 itself, so jmotif-sax's now optional
  JCommander changes nothing here.
- **Results change, NaN (GI-A2-02):** NaN values are filled by linear interpolation before SAX,
  as `TSProcessor.interpolateNaN` does; leading and trailing NaN take the nearest value. Before,
  NaN reached the SAX words and `approxDist` was NaN. A series with NaN now gives the same
  results as the series filled by `interpolateNaN`. On a 400-point sine with NaN at 100 and 101,
  `RulePrunerPrinter -b "10 30 10 2 4 2 3 4 1"` gives a best point with `approxDist` 0.4779 (was
  NaN), and Sequitur at window 30, PAA 4, alphabet 4, EXACT finds 22 rules (was 21).
- **Results change, SD:** with jmotif-sax's corrected SD, a PAA value that is 0 up to rounding
  can land on the other side of the middle cut, which changes one letter in rare windows: 81 of
  the 1.17 million windows of the five README table series whose rows change (ECG 300: 10,155
  Sequitur rules, was 10,131; maximum frequency 834, was 933). A flat window whose SD was NaN
  now gives middle letters (asys40 at window 50, PAA 5, alphabet 5: 159 of 7,451 windows). No
  letter changed because of the new cuts.
- **Results change, approximation distance:** a window below the threshold counts as zeros, so
  `approxDist` changes on a series that has such windows, mostly downward. At window 30, PAA 4,
  alphabet 4 it falls from 1.575 to 0.467 on asys40, from 217.4 to 0.484 on gps_track and by
  4.6% on mitdbx_108 (13% at window 20, PAA 3, alphabet 3); on stdb_308 it rises by 8.3e-5
  relative. Where no window is below the threshold, distances move only in the last digits, by
  at most 2.4e-12 relative on 120 such grid points of the test data, so `RulePrunerPrinter`
  output files differ there too.
- **Now an error (GI-A2-11):** +Inf or -Inf in a series (`series must be finite, got Inf at
  index 100`), a series of NaN only, and, in the library methods, a threshold of 0, a negative
  value, NaN or +Infinity throw `IllegalArgumentException`. Before, all of these ran, with
  `approxDist` NaN for an infinite value; the CLIs exited 0. The CLIs now print one `Error:`
  line (`TS2Grammar` exit 1, `RulePrunerPrinter` 255; #47).

### Command-line tools
- **Errors after parsing give one line:** `TS2Grammar` and `RulePrunerPrinter` print one
  `Error:` line, exit 1 and 255 (the codes of their argument errors) and write no output for a
  missing or unreadable input, an output they cannot write, a series of NaN only, and a
  `SAXException` or `IllegalArgumentException` from the library code. Before: stack traces,
  exit 0 for `TS2Grammar` with an unwritable output, and exit 0 on an all-NaN series. The checks
  of the series against the window and the `-b` grid, which printed the message alone, now start
  with `Error:` too, such as `Error: the series is empty` (ruling 75; #47).
- **`TS2Grammar -w`, `-p` and `-a` are checked while parsing,** with the `-b` grid's bounds:
  window at least 2, PAA at least 1 and at most the window, alphabet 2 to 20. A series shorter
  than the window gets `Error: the window size 30 exceeds the series length 1`. Before, `-p 0`
  wrote a grammar of R0 only with exit 0, and the other values ended in a stack trace (#47).
- **No arguments:** both CLIs print the usage on stderr and exit with their argument-error code,
  `TS2Grammar` 1 (was 10) and `RulePrunerPrinter` 255 (was 0); `--help` exits 0 (#47).
- **`RulePrunerPrinter` writes its output file once the whole grid is sampled;** before, a run
  that failed part way left the rows sampled so far (#47).
- **`TS2Grammar` output:** the minima in `# length`, `# ruleuse`, `# occurrence` and
  `# coverage` were always 0 and now give the smallest value (ecg0606 at the defaults: length
  31, was 0), and so does the closing summary line. The first rule marker reads `/// R0`, was
  `#/// R0`. Other lines are unchanged (#47).
- **The `-P single` jar logs INFO on stderr.** It had no Logback configuration, so Logback
  printed DEBUG and INFO lines on stdout: 480 around `RulePrunerPrinter`'s one result line on
  ecg0606. The jar now leaves out the dependencies' `module-info.class` and any
  `simplelogger.properties` (jmotif-sax 2.0.3 shipped one, unused).
  `-Dlogback.configurationFile=<file>` overrides the configuration (#47).
- **Release build:** javadoc runs doclint and a javadoc error fails the build (#47).

### Build
- **Version:** master is now `2.2.0-SNAPSHOT` (`2.1.2-SNAPSHOT` until the result changes
  above). It carried the released version `2.1.1` after the release, so a `mvn install` from
  master put unreleased code into the local repository under the released coordinates.
- **CI (GI-7):** the quality job no longer clones jMotif/SAX master and runs
  `mvn install` on it. The build job did the same from 2026-07-09 to 07-26. Whenever SAX
  master carried the version GI pins, the installed jar took the place of the released one,
  and the quality job could save it into the Maven cache that the ubuntu build job restores
  (both use one cache key). This happened twice with code that differed from the release:
  - From 2026-07-20 to 07-22, SAX master was still labelled 2.0.1, GI's pin, and carried
    unreleased changes to classes GI uses: 836a318 (`SAXProcessor` approximation distance),
    b924ea8 (`TSProcessor` mean, variance and SD) and 20c5bca (`SAXProcessor`,
    `SAXWorker`). GI master CI on f7f5e89, 2c8dcb3 and 7633630 built and tested against that
    code in both jobs. All three runs passed; whether any result differs against the
    released 2.0.1 was not measured.
  - On 2026-12-03, SAX master was labelled 2.0.2, GI's pin, and carried unreleased changes
    in classes GI does not use (discord search, tinker tools).

  The job now resolves the pinned jmotif-sax from Maven Central, as the build job and every
  consumer do. `TestBuildConfig` fails if any workflow `run:` step, including one folded over
  several lines, runs `mvn ... install`. The 2.1.0 entry below is corrected.

### Docs
- **README (GI-28):** the Sequitur and RePair comparison says that the two expand a rule with
  and without a trailing space, so `getCoverDelta` differs between them for the same rule.
- **README:** the Sequitur and RePair table is regenerated from the series in
  `src/resources/test-data` with this code. The old table did not match 2.1.1 either: for
  example, it gave NPRS 43 as 4,000 points (the file has 18,020) and ECG 0606 as 67 Sequitur
  rules (2.1.1 finds 68). This release moves RePair's rule counts (by up to 8) and coverage
  depth (by 0.2 to 1.0). Times are now the best of three runs on one machine; the old ones came from
  another. The RePair example output is updated for the tie rule.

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
- **CI:** removed the source-install of jmotif-sax — the pom's pinned version resolves
  from Maven Central, so the source-built jar was never used (CI silently tested against
  different dependency code than local builds). *Correction:* the source-built jar was used.
  From 2026-07-09 until jmotif-sax master moved to 2.0.2 on 07-22, the install carried the
  pinned version 2.0.1, and the build job tested against it. The step was removed from the
  build job only; the quality job kept it until GI-7 (see Unreleased).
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

## [2.0.0] — 2026-06-28

First release of the aligned 2.x line. See git tag `jmotif-gi-2.0.0` and
[jmotif-conformance](https://github.com/jMotif/jmotif-conformance) RePair golden tests.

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

- Pre-1.0 release with an improved RePair implementation.

## [0.1.0 – 0.8.5] — 2015-06-17 to 2015-11-04

- Initial development and the lifecycle of the parallel RePair implementation.
- Tags: 0.1.0 (2015-06-17), 0.2.0 (2015-06-21), 0.3.0 (2015-06-23), 0.4.0 (2015-08-08),
  0.5.0 (2015-09-02), 0.6.0 (2015-09-03), 0.7.0 (2015-09-04), 0.8.0 (2015-09-11),
  0.8.1 (2015-09-23), 0.8.2 (2015-10-12), 0.8.3 (2015-10-29), 0.8.4 (2015-10-30),
  0.8.5 (2015-11-04). The tag `GI-0.0.1` (2015-06-17) predates the `jmotif-gi-` tag names
  and was not published to Maven Central.
