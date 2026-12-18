# GI — Sequitur and RePair grammar induction for time series
[![build](https://github.com/jMotif/GI/actions/workflows/maven.yml/badge.svg)](https://github.com/jMotif/GI/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/net.seninp/jmotif-gi)](https://central.sonatype.com/artifact/net.seninp/jmotif-gi)
[![coverage](https://codecov.io/github/jMotif/GI/graph/badge.svg?branch=master)](https://codecov.io/github/jMotif/GI?branch=master)
[![License](https://img.shields.io/github/license/jMotif/GI)](LICENSE)

jmotif-gi is a Java library that implements two grammar induction algorithms, Sequitur [1] (online) and RePair [2] (offline), for pattern mining in SAX-discretized time series. Both produce the same rule data structures, which [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src) uses to find variable-length motifs and anomalies. It is released under [GPL-2.0-only](LICENSE).

**The jMotif SAX stack:** [jmotif-sax](https://github.com/jMotif/SAX) (Java: SAX, HOT-SAX, EMMA) · **jmotif-gi** (Java: Sequitur, RePair) · [sax-vsm](https://github.com/jMotif/sax-vsm_classic) (Java: SAX-VSM) · [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src) (Java: GUI, RRA) · [jmotif-R](https://github.com/jMotif/jmotif-R) (R) · [saxpy](https://github.com/seninp/saxpy) (Python) · [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) (shared tests)

**Contents:** [Install](#install) · [Usage](#usage) · [Conventions shared across implementations](#conventions-shared-across-implementations) · [Performance](#performance) · [Development](#development) ([what's new](#whats-new)) · [References](#references) · [Citing this work](#citing-this-work)

## Install

From Maven Central (also on [GitHub Packages](https://github.com/jMotif/GI/packages)):

```xml
<dependency>
  <groupId>net.seninp</groupId>
  <artifactId>jmotif-gi</artifactId>
  <version>2.2.0</version>
</dependency>
```

Gradle: `implementation("net.seninp:jmotif-gi:2.2.0")`

Requires Java 21 or newer. jmotif-gi 2.2.0 depends on jmotif-sax 2.1.0, which fills NaN values by linear interpolation and rejects infinite values.

## Usage

### Sequitur

`SequiturFactory.runSequitur()` builds a grammar from a string of tokens separated by spaces:

```java
String input = "a b a b c a b c d a b c d e a b c d e f";

SAXRule r = SequiturFactory.runSequitur(input);

System.out.println(r.printRules());
```

prints (tab-separated):

```text
Number	Name	Level	Occurr.	Usage	Yield	Rule str	Expaneded	Indexes
 0	R0	0	1	0	0	R1 R2 R3 R4 R4 f 	a b a b c a b c d a b c d e a b c d e f	[0]
 1	R1	1	5	2	2	a b 	a b 	[0, 2, 5, 9, 14]
 2	R2	1	4	2	3	R1 c 	a b c 	[2, 5, 9, 14]
 3	R3	1	3	2	4	R2 d 	a b c d 	[5, 9, 14]
 4	R4	1	2	2	5	R3 e 	a b c d e 	[9, 14]
```

`r.toGrammarRulesData()` returns the rules as [GrammarRules](https://github.com/jMotif/GI/blob/master/src/main/java/net/seninp/gi/logic/GrammarRules.java), an iterable collection of [GrammarRuleRecord](https://github.com/jMotif/GI/blob/master/src/main/java/net/seninp/gi/logic/GrammarRuleRecord.java).

For a time series, `SequiturFactory.series2SequiturRules()` discretizes the series with SAX, infers the grammar, and maps each rule back to the time series intervals it covers. This example reads `src/resources/test-data/ecg0606.txt` from this repository. `TSProcessor` and `NumerosityReductionStrategy` come from jmotif-sax; the last argument, `0.01`, is the z-normalization threshold:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);

// SAX via sliding window (window 100, PAA 4, alphabet 4, EXACT reduction), then Sequitur
GrammarRules rules = SequiturFactory.series2SequiturRules(series, 100, 4, 4,
    NumerosityReductionStrategy.EXACT, 0.01);

GrammarRuleRecord rec = rules.get(1);
System.out.println(rec.getRuleName() + " -> " + rec.getRuleString().trim() + " covers "
    + rec.getRuleIntervals());
```

prints:

```text
R1 -> adcc adbc covers [[0-111], [138-254], [287-404], [443-556], [587-697], [732-844], [875-991], [1019-1135], [1164-1281], [1311-1428], [1461-1578], [1758-1874], [1905-2021], [2050-2166], [2192-2299]]
```

Since 2.1.0 each `SAXRule` created by `SequiturFactory.runSequitur()` (or by `new SAXRule()`) holds its own grammar, so concurrent runs do not share state. The Sequitur code follows [Eibe Frank's Java implementation](https://github.com/craignm/sequitur).

### RePair

`RePairFactory.buildGrammar()` builds a grammar from a string of tokens separated by spaces:

```java
String input = "abc abc cba cba bac xxx abc abc cba cba bac";

RePairGrammar rg = RePairFactory.buildGrammar(input);

System.out.println(rg.toGrammarRules());
```

prints:

```text
R0 -> R4 xxx R4 
R1 -> abc abc  : abc abc, [0, 6]
R2 -> R1 cba  : abc abc cba, [0, 6]
R3 -> R2 cba  : abc abc cba cba, [0, 6]
R4 -> R3 bac  : abc abc cba cba bac, [0, 6]
```

Here four digrams occur twice, and `abc abc` comes first. Since 2.2.0, when several digrams are equally frequent, RePair takes the one that occurs first in the current string. It replaces a digram's occurrences left to right.

`RePairFactory.buildGrammar()` also accepts `SAXRecords`, and `RePairGrammar.buildIntervals()` maps the rules back to the time series.

The current RePair implementation dates from 0.9.0 and runs on one thread. Earlier releases also had a parallel version, tagged `old_repair`, in which the cost of inter-thread communication and synchronization outweighed the gain.

### Rule pruning

`RulePrunerFactory.performPruning(series, rules)` returns copies of the rules it keeps, R0 always among them, with rule strings rewritten to name kept rules only. The kept rules cover the same points of the series as the whole grammar; they are chosen greedily, so the set is not always the smallest.

Pruning ranks a rule by `RulePruningAlgorithm.getCoverDelta`, which counts the characters of the rule's expanded string. Sequitur writes that string with a trailing space (`a b c `) and RePair without one (`a b c`), so the same rule gets a different delta under each algorithm.

### Command-line tools

The jar with dependencies (see [Building](#building)) has two command-line tools; `--help` lists their options.

`TS2Grammar` writes the grammar of a time series, with each rule's occurrences, to a file. It uses Sequitur unless `-g RePair` is given:

```sh
java -cp target/jmotif-gi-*-jar-with-dependencies.jar net.seninp.gi.cli.TS2Grammar \
  -d src/resources/test-data/ecg0606.txt -o grammar.txt -w 100 -p 4 -a 4 --strategy EXACT
```

`RulePrunerPrinter`, the jar's main class, infers and prunes a grammar for every combination of window, PAA and alphabet size in a grid given with `-b`, and writes one line per combination.

## Conventions shared across implementations

- Sequitur exists in Java only; jmotif-R and saxpy implement RePair.
- saxpy (from 2.2.0) and jmotif-R (from 1.4.0) break RePair ties and order replacements as jmotif-gi 2.2.0 does (see [RePair](#repair)). On 2026-12-18 jmotif-gi 2.2.0, saxpy 2.4.0 and jmotif-R 1.4.0 built the same grammar from five test strings, among them the example above.
- Under EXACT and MINDIST numerosity reduction, RRA in saxpy 2.4.0 and jmotif-R 1.4.0 ends a rule interval at the first window of its last word; jmotif-gi 2.2.0 ends it at the last window that word stands for. With NONE the three agree.
- [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) holds the RePair checks the three implementations share: decompression round-trip and the paper example.

## Performance

With sliding window 150, PAA 6, alphabet 4 and EXACT numerosity reduction, on 16 series from `src/resources/test-data`, Sequitur and RePair differ in these ways:

- Sequitur infers a grammar faster, on all 16 series. The table's time columns, which are older, have it faster on 9; see the note under the table.
- Neither produces more rules throughout: Sequitur has more on 8 of the 16 series and fewer on 8. Its most frequent rule occurs less often than RePair's on 14 series and equally often on 2 (max.freq.).
- Sequitur rule coverage depth is lower than that of RePair on all 16 series.

GrammarViz, whose RRA discord search takes its candidates from these grammars, and [SAX-VSM-G](https://github.com/jMotif/sax-vsm-g) (archived 2026-12-02) build on them, so these differences carry over to their results.

The table gives the numbers:

- **rules**: number of rules in the grammar, R0 included
- **time**: milliseconds, best of three runs on one machine
- **cov.dpth**: mean number of rule intervals covering a point, R0 excluded
- **max.freq.**: most occurrences of one rule, R0 excluded

<table>
<tr><th rowspan="2">Dataset</th><th rowspan="2">Size</th><th colspan="4">Sequitur</th><th colspan="4">RePair</th></tr>
<tr><td>rules</td><td>time</td><td>cov.dpth</td><td>max.freq.</td><td>rules</td><td>time</td><td>cov.dpth</td><td>max.freq.</td></tr>
<tr><td>Daily commute</td><td>17175</td><td>278</td><td>11</td><td>13.2</td><td>53</td><td>345</td><td>21</td><td>18.6</td><td>53</td></tr>
<tr><td>Dutch power demand</td><td>35040</td><td>916</td><td>25</td><td>28</td><td>119</td><td>774</td><td>31</td><td>30.2</td><td>166</td></tr>
<tr><td>ECG 0606</td><td>2299</td><td>68</td><td>&lt;1</td><td>22.4</td><td>12</td><td>74</td><td>2</td><td>38.4</td><td>14</td></tr>
<tr><td>ECG 108</td><td>21600</td><td>529</td><td>6</td><td>19.3</td><td>43</td><td>484</td><td>9</td><td>21.6</td><td>46</td></tr>
<tr><td>ECG 15</td><td>15000</td><td>279</td><td>5</td><td>22.3</td><td>60</td><td>243</td><td>8</td><td>26.6</td><td>70</td></tr>
<tr><td>ECG 300</td><td>536976</td><td>10155</td><td>963</td><td>35</td><td>834</td><td>7719</td><td>258</td><td>36.5</td><td>1658</td></tr>
<tr><td>ECG 308</td><td>5400</td><td>129</td><td>1</td><td>13.5</td><td>14</td><td>144</td><td>1</td><td>22.8</td><td>15</td></tr>
<tr><td>ECG 318</td><td>586086</td><td>7189</td><td>576</td><td>28.2</td><td>1535</td><td>5102</td><td>208</td><td>29.7</td><td>2941</td></tr>
<tr><td>Insect</td><td>18667</td><td>633</td><td>4</td><td>17.6</td><td>22</td><td>586</td><td>5</td><td>18.7</td><td>31</td></tr>
<tr><td>Respiration, NPRS 43</td><td>18020</td><td>883</td><td>7</td><td>26.8</td><td>26</td><td>800</td><td>6</td><td>27.6</td><td>43</td></tr>
<tr><td>Respiration, NPRS 44</td><td>24125</td><td>1201</td><td>13</td><td>28.9</td><td>39</td><td>1076</td><td>9</td><td>29.2</td><td>59</td></tr>
<tr><td>TEK14</td><td>5000</td><td>209</td><td>1</td><td>27.6</td><td>78</td><td>235</td><td>1</td><td>32.9</td><td>130</td></tr>
<tr><td>TEK16</td><td>5000</td><td>186</td><td>1</td><td>26.5</td><td>100</td><td>206</td><td>2</td><td>32.1</td><td>157</td></tr>
<tr><td>TEK17</td><td>5000</td><td>195</td><td>1</td><td>27</td><td>98</td><td>207</td><td>1</td><td>32.1</td><td>155</td></tr>
<tr><td>Video dataset</td><td>11251</td><td>289</td><td>1</td><td>17.9</td><td>27</td><td>292</td><td>2</td><td>22.1</td><td>31</td></tr>
<tr><td>Winding</td><td>2500</td><td>72</td><td>&lt;1</td><td>10.9</td><td>5</td><td>223</td><td>1</td><td>33.6</td><td>5</td></tr>
</table>

The rules, cov.dpth and max.freq. columns are from jmotif-gi 2.2.0 with jmotif-sax 2.1.0. The time columns are older: they were measured with jmotif-sax 2.0.3, and the Sequitur times before jmotif-gi 2.2.0 changed Sequitur's occurrence lists. In them Sequitur is faster on 9 series, slower on 4 and equal on 3.

`EvaluatorSequiturRepair`, in the test sources, computes the table's columns. It times more than inference: `runSequitur`, `toGrammarRulesData` and `updateRuleIntervals` for Sequitur; `buildGrammar`, `buildIntervals` and `toGrammarRulesData`, without `expandRules()`, for RePair. At master it runs ECG 300 and ECG 318 only, times one run of each, and reproduces their rules, cov.dpth and max.freq. values. For inference alone, on 2026-12-18 with jmotif-gi 2.2.0 and jmotif-sax 2.1.0, `runSequitur` took less time than `buildGrammar` on all 16 series (ECG 300: 48 ms against 261 ms).

## Development

### Building

The build uses Maven:

```sh
mvn package
```

This runs the tests and writes `target/jmotif-gi-<version>.jar`. The `single` profile (`mvn package -P single`) also builds `target/jmotif-gi-<version>-jar-with-dependencies.jar`.

### What's new

**2.2.0** (2026-12-07)

- **Results differ from 2.1.1** in RePair intervals, yields and tie order, in Sequitur occurrence lists, in the R0 record and in rule pruning.
- Depends on **jmotif-sax 2.1.0** (see [Install](#install)).
- `TS2Grammar` and `RulePrunerPrinter` report bad arguments, bad `-b` grids and files they cannot read or write with one `Error:` line; the maxima of `RulePrunerPrinter -b` are inclusive.
- The jar includes `META-INF/LICENSE` and no longer ships the `tinker` tools.

[CHANGELOG.md](CHANGELOG.md) lists every release, with dates, and the unreleased changes on master.

## References

[1] Nevill-Manning, C.G., Witten, I.H., *Identifying Hierarchical Structure in Sequences: A linear-time algorithm*, Journal of Artificial Intelligence Research, 7, 67–82, 1997. https://doi.org/10.1613/jair.374

[2] Larsson, N.J., Moffat, A., *Offline dictionary-based compression*, Proceedings DCC'99 Data Compression Conference, 296–305, 1999. https://doi.org/10.1109/DCC.1999.755679

## Citing this work

If you use this implementation in academic work, please cite the GrammarViz 2.0 paper:

Senin, P., Lin, J., Wang, X., Oates, T., Gandhi, S., Boedihardjo, A.P., Chen, C., Frankenstein, S., Lerner, M., *GrammarViz 2.0: A Tool for Grammar-Based Pattern Discovery in Time Series*, Machine Learning and Knowledge Discovery in Databases (ECML PKDD 2014, Part III), Lecture Notes in Computer Science 8726, 468–472, 2014. https://doi.org/10.1007/978-3-662-44845-8_37

## Made with Aloha!
![Made with Aloha!](https://raw.githubusercontent.com/GrammarViz2/grammarviz2_src/master/src/resources/assets/aloha.jpg)
