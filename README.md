# GI — Sequitur and RePair grammar induction for time series
[![build](https://github.com/jMotif/GI/actions/workflows/maven.yml/badge.svg)](https://github.com/jMotif/GI/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/net.seninp/jmotif-gi)](https://central.sonatype.com/artifact/net.seninp/jmotif-gi)
[![coverage](https://codecov.io/github/jMotif/GI/graph/badge.svg?branch=master)](https://codecov.io/github/jMotif/GI?branch=master)
[![License](https://img.shields.io/github/license/jMotif/GI)](LICENSE)

A Java library that implements two grammar induction algorithms, Sequitur [1] (online) and RePair [2] (offline), for pattern mining in SAX-discretized time series. Both produce the same rule data structures, which [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src) uses to find variable-length motifs and anomalies. It is released under [GPL v2.0](LICENSE).

**Also in:** Java ([SAX](https://github.com/jMotif/SAX)) · R ([jmotif](https://cran.r-project.org/package=jmotif)) · Python ([saxpy](https://pypi.org/project/saxpy/)) — related: [SAX-VSM](https://github.com/jMotif/sax-vsm_classic), [GrammarViz](https://github.com/GrammarViz2/grammarviz2_src), [conformance tests](https://github.com/jMotif/jmotif-conformance)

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

Requires Java 21 or newer. jmotif-gi 2.2.0 depends on jmotif-sax 2.1.0, which fills NaN values by linear interpolation and rejects infinite values (2.1.1 depends on jmotif-sax 2.0.3).

## Building

The build uses Maven:

```
$ mvn package
```

This writes `target/jmotif-gi-<version>.jar`. The `single` profile (`mvn package -P single`) also builds `target/jmotif-gi-<version>-jar-with-dependencies.jar`.

## Sequitur API

The Sequitur code follows [Eibe Frank's Java implementation](https://github.com/craignm/sequitur). Since 2.1.0 each `SAXRule` created by `SequiturFactory.runSequitur()` (or by `new SAXRule()`) holds its own grammar, so concurrent inferences do not share state:

```java
String input = "a b a b c a b c d a b c d e a b c d e f";

SAXRule r = SequiturFactory.runSequitur(input);

System.out.println(r.printRules());
```

prints (tab-separated):

```
Number	Name	Level	Occurr.	Usage	Yield	Rule str	Expaneded	Indexes
 0	R0	0	0	0	0	R1 R2 R3 R4 R4 f 	a b a b c a b c d a b c d e a b c d e f	[]
 1	R1	1	5	2	2	a b 	a b 	[0, 2, 5, 9, 14]
 2	R2	1	4	2	3	R1 c 	a b c 	[2, 5, 9, 14]
 3	R3	1	3	2	4	R2 d 	a b c d 	[5, 9, 14]
 4	R4	1	2	2	5	R3 e 	a b c d e 	[9, 14]
```

`r.toGrammarRulesData()` returns the rules as [GrammarRules](https://github.com/jMotif/GI/blob/master/src/main/java/net/seninp/gi/logic/GrammarRules.java), an iterable collection of [GrammarRuleRecord](https://github.com/jMotif/GI/blob/master/src/main/java/net/seninp/gi/logic/GrammarRuleRecord.java). For a time series, `SequiturFactory.series2SequiturRules()` discretizes the series with SAX, infers the grammar, and maps each rule back to the time series intervals it covers. This example reads `src/resources/test-data/ecg0606.txt` from this repository; `TSProcessor` and `NumerosityReductionStrategy` come from jmotif-sax:

```java
double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);

// SAX via sliding window (window 100, PAA 4, alphabet 4, EXACT reduction), then Sequitur
GrammarRules rules = SequiturFactory.series2SequiturRules(series, 100, 4, 4,
    NumerosityReductionStrategy.EXACT, 0.01);

GrammarRuleRecord rec = rules.get(1);
System.out.println(rec.getRuleName() + " -> " + rec.getRuleString().trim() + " covers "
    + rec.getRuleIntervals());
```

```
R1 -> adcc adbc covers [[0-111], [138-254], [287-404], [443-556], [587-697], [732-844], [875-991], [1019-1135], [1164-1281], [1311-1428], [1461-1578], [1758-1874], [1905-2021], [2050-2166], [2192-2299]]
```

## RePair API

RePair uses the same `GrammarRules` and `GrammarRuleRecord` data structures as Sequitur, so GrammarViz can use either algorithm:

```java
String input = "abc abc cba cba bac xxx abc abc cba cba bac";

RePairGrammar rg = RePairFactory.buildGrammar(input);

System.out.println(rg.toGrammarRules());
```

prints:

```
R0 -> R4 xxx R4 
R1 -> abc abc  : abc abc, [0, 6]
R2 -> R1 cba  : abc abc cba, [0, 6]
R3 -> R2 cba  : abc abc cba cba, [0, 6]
R4 -> R3 bac  : abc abc cba cba bac, [0, 6]
```

Since 2.2.0, when several digrams are equally frequent, RePair takes the one that occurs first in the current string, and it replaces a digram's occurrences left to right; saxpy 2.2.0 and jmotif-R 1.4.0 follow the same rules, so the three build the same grammar from the same string. Here four digrams occur twice, and `abc abc` comes first.

`RePairFactory.buildGrammar()` also accepts SAX records, and `RePairGrammar.buildIntervals()` maps the rules back to the time series.

RePair can be parallelized, but in an earlier parallel version the cost of inter-thread communication and synchronization outweighed the gain. The current implementation (since 0.8.6) is single-threaded; the parallel one is tagged `old_repair` in the repository.

Cross-language RePair checks (decompression round-trip and the tie-free paper example) live in [jmotif-conformance](https://github.com/jMotif/jmotif-conformance) alongside the SAX stack tests.

## Sequitur and RePair compared

The two algorithms perform similarly, with these differences:
 -   Sequitur is slower than RePair
 -   Sequitur tends to produce more rules, but Sequitur rules occur less often than RePair rules
 -   Sequitur rule subsequences vary more in length
 -   Sequitur rules usually cover more points than RePair rules
 -   Sequitur rule coverage depth is lower than that of RePair
 -   Sequitur expands a rule with a trailing space (`a b c `) and RePair without one (`a b c`), so `RulePruningAlgorithm.getCoverDelta`, which counts the expanded string's characters, gives the same rule a different delta under each algorithm

These differences affect the time series analysis built on the grammar, such as GrammarViz, RRA, and the archived [SAX-VSM-G](https://github.com/jMotif/sax-vsm-g) (archived 2026-12-02). The table lists numbers from runs of both algorithms with sliding window 150, PAA 6, alphabet 4, and EXACT numerosity reduction, on the series in `src/resources/test-data` (rules, cov.dpth and max.freq from jmotif-gi 2.2.0 with jmotif-sax 2.1.0; time in milliseconds, best of three runs on one machine, measured with jmotif-sax 2.0.3; cov.dpth is the mean number of rule intervals covering a point, and max.freq the most occurrences of one rule). Since 2.2.0 a Sequitur rule lists every occurrence in the parse tree, including its copies inside other rules, as RePair does; this raises Sequitur's cov.dpth on all 16 series (ECG 0606 from 19.0 to 22.4) and max.freq on 3. The Sequitur times were measured before that change. jmotif-sax 2.1.0's corrected standard deviation changes the SAX word of a few windows (81 of the 1.17 million in ECG 300, ECG 318, NPRS 43, NPRS 44 and TEK14), which moves the rule counts of those five series by up to 24.

<table><tr><th rowspan="2">Dataset</th><th rowspan="2">Size</th><th colspan="4">Sequitur</th><th colspan="4">RePair</th></tr><tr><td>rules</td><td>time</td><td>cov.dpth</td><td>max.freq.</td><td>rules</td><td>time</td><td>cov.dpth</td><td>max.freq.</td></tr><tr><td>Daily commute</td><td>17175</td><td>278</td><td>11</td><td>13.2</td><td>53</td><td>345</td><td>21</td><td>18.6</td><td>53</td></tr><tr><td>Dutch power demand</td><td>35040</td><td>916</td><td>25</td><td>28</td><td>119</td><td>774</td><td>31</td><td>30.2</td><td>166</td></tr><tr><td>ECG 0606</td><td>2299</td><td>68</td><td>&lt;1</td><td>22.4</td><td>12</td><td>74</td><td>2</td><td>38.4</td><td>14</td></tr><tr><td>ECG 108</td><td>21600</td><td>529</td><td>6</td><td>19.3</td><td>43</td><td>484</td><td>9</td><td>21.6</td><td>46</td></tr><tr><td>ECG 15</td><td>15000</td><td>279</td><td>5</td><td>22.3</td><td>60</td><td>243</td><td>8</td><td>26.6</td><td>70</td></tr><tr><td>ECG 300</td><td>536976</td><td>10155</td><td>963</td><td>35</td><td>834</td><td>7719</td><td>258</td><td>36.5</td><td>1658</td></tr><tr><td>ECG 308</td><td>5400</td><td>129</td><td>1</td><td>13.5</td><td>14</td><td>144</td><td>1</td><td>22.8</td><td>15</td></tr><tr><td>ECG 318</td><td>586086</td><td>7189</td><td>576</td><td>28.2</td><td>1535</td><td>5102</td><td>208</td><td>29.7</td><td>2941</td></tr><tr><td>Insect</td><td>18667</td><td>633</td><td>4</td><td>17.6</td><td>22</td><td>586</td><td>5</td><td>18.7</td><td>31</td></tr><tr><td>Respiration, NPRS 43</td><td>18020</td><td>883</td><td>7</td><td>26.8</td><td>26</td><td>800</td><td>6</td><td>27.6</td><td>43</td></tr><tr><td>Respiration, NPRS 44</td><td>24125</td><td>1201</td><td>13</td><td>28.9</td><td>39</td><td>1076</td><td>9</td><td>29.2</td><td>59</td></tr><tr><td>TEK14</td><td>5000</td><td>209</td><td>1</td><td>27.6</td><td>78</td><td>235</td><td>1</td><td>32.9</td><td>130</td></tr><tr><td>TEK16</td><td>5000</td><td>186</td><td>1</td><td>26.5</td><td>100</td><td>206</td><td>2</td><td>32.1</td><td>157</td></tr><tr><td>TEK17</td><td>5000</td><td>195</td><td>1</td><td>27</td><td>98</td><td>207</td><td>1</td><td>32.1</td><td>155</td></tr><tr><td>Video dataset</td><td>11251</td><td>289</td><td>1</td><td>17.9</td><td>27</td><td>292</td><td>2</td><td>22.1</td><td>31</td></tr><tr><td>Winding</td><td>2500</td><td>72</td><td>&lt;1</td><td>10.9</td><td>5</td><td>223</td><td>1</td><td>33.6</td><td>5</td></tr></table>

## What's new

2.2.0 (2026-12-07):

* **results change:** RePair intervals, yields and tie order, Sequitur occurrences, R0 and rule pruning; depends on **jmotif-sax 2.1.0** (NaN imputed, infinite values rejected)
* the CLIs report bad arguments, grids and files with one `Error:` line; `RulePrunerPrinter -b` maxima are inclusive
* the jar holds `META-INF/LICENSE` and no longer the `tinker` tools

[CHANGELOG.md](CHANGELOG.md) lists every release, with dates, and the unreleased changes on master.

### Earlier releases

`2.1.1`
  * depends on **jmotif-sax 2.0.3**: HOT-SAX and brute-force discord search consider the last window, and HOT-SAX runs about 3× faster with the same results
  * `GIAlgorithm.toString()` returns "RePair" (was "Re-Pair"); `fromValue` still accepts "re-pair"
  * updated dependencies (SLF4J 2.0.20, Logback 1.6.8, JCommander 1.82) and build plugins

`2.1.0`
  * **Sequitur is no longer JVM-global**: all inference state lives in a per-run `SequiturGrammar` created by `new SAXRule()`, so concurrent inferences are isolated; output is byte-identical to 2.0.2
  * API changes: `SAXRule.printRules()` is now an instance method; the public static `theSubstituteTable` field is removed; `SAXRule.reset()` is a deprecated no-op
  * depends on **net.seninp:hierarchical-clustering 2.0.0** (maintained fork of `com.apporiented:hierarchical-clustering`; same Java packages) and **jmotif-sax 2.0.2**

`2.0.2`
  * a PMD and SpotBugs quality gate (`-Pquality`), and fixes for the resource leaks it found
  * RePair no longer crashes on empty, blank, or null input; `RePairGrammar.toGrammarRules()` includes the `R0 -> ...` line in its return value instead of printing it

`2.0.1`
  * depends on **jmotif-sax 2.0.1**; SLF4J 2.0.9, Logback 1.3.14

`2.0.0`
  * **the build now targets Java 21** (was Java 8); depends on **jmotif-sax 2.0.0**
  * Maven dependency scopes tightened (JUnit test-only, Logback runtime); JaCoCo upgraded to 0.8.15
  * CI runs a Java 21/25 matrix; Codecov upload gated to the Java 21 leg
  * RePair paper golden test aligned with jmotif-R/saxpy (`xxx` token, `R4 xxx R4`)

`1.1.0`
  * maintenance release: jmotif-sax 1.2.0, updated dependencies, CI moved to GitHub Actions

`1.0.1`
  * optimized rule pruning algorithm
  * `GrammarRules`, `GrammarRuleRecord`, and `RuleInterval` implement `Serializable`

`1.0.0`
  * more tests & [GrammarViz 3.0](https://github.com/GrammarViz2/grammarviz2_src) release

`0.8.6`
  * pre-1.0 release with improved RePair implementation

`0.0.1 - 0.8.5`
  * initial code development, parallel RePair implementation lifecycle

## References

[1] Nevill-Manning, C.G. and Witten, I.H., [*"Identifying Hierarchical Structure in Sequences: A linear-time algorithm"*](https://doi.org/10.1613/jair.374), Journal of Artificial Intelligence Research, 7, 67-82, (1997).

[2] Larsson, N.J.; Moffat, A., [*"Offline dictionary-based compression"*](https://doi.org/10.1109/DCC.1999.755679), Data Compression Conference, 1999. Proceedings. DCC '99, pp. 296-305, 29-31 Mar 1999.

## Citing this work

If you use this implementation in academic work, please cite our [GrammarViz 2.0 paper](https://doi.org/10.1007/978-3-662-44845-8_37):

[Citation] Senin, P., Lin, J., Wang, X., Oates, T., Gandhi, S., Boedihardjo, A.P., Chen, C., Frankenstein, S., Lerner, M., [*GrammarViz 2.0: a tool for grammar-based pattern discovery in time series*](https://doi.org/10.1007/978-3-662-44845-8_37), ECML/PKDD Conference, 2014.

## Made with Aloha!
![Made with Aloha!](https://raw.githubusercontent.com/GrammarViz2/grammarviz2_src/master/src/resources/assets/aloha.jpg)
