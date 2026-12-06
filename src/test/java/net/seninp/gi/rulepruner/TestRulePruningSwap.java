package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;
import net.seninp.gi.GIAlgorithm;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.gi.repair.RePairFactory;
import net.seninp.gi.repair.RePairGrammar;
import net.seninp.gi.sequitur.SAXRule;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.SAXProcessor;
import net.seninp.jmotif.sax.TSProcessor;
import net.seninp.jmotif.sax.alphabet.NormalAlphabet;
import net.seninp.jmotif.sax.datastructure.SAXRecords;

/**
 * Greedy pruning stops when no rule covers a new point, then swaps one unchosen rule in for two or
 * more chosen ones while coverage stays the same (GI-6).
 */
public class TestRulePruningSwap {

  /** A change that stops the swap loop from ending fails here instead of hanging the build. */
  @Rule
  public Timeout perTest = Timeout.seconds(30);

  private static GrammarRuleRecord rule(int id, String str, int start, int end) {
    return rule(id, str, new int[] { start, end });
  }

  /** A rule with one interval [bounds[i], bounds[i + 1]) per pair of bounds. */
  private static GrammarRuleRecord rule(int id, String str, int[] bounds) {
    GrammarRuleRecord r = new GrammarRuleRecord();
    r.setRuleNumber(id);
    r.setRuleString(str);
    r.setExpandedRuleString(str);
    ArrayList<RuleInterval> intervals = new ArrayList<RuleInterval>();
    int[] occurrences = new int[bounds.length / 2];
    for (int i = 0; i < bounds.length; i += 2) {
      intervals.add(new RuleInterval(bounds[i], bounds[i + 1]));
      occurrences[i / 2] = bounds[i];
    }
    r.setRuleIntervals(intervals);
    r.setOccurrences(occurrences);
    return r;
  }

  private static GrammarRules grammar(boolean reversed, GrammarRuleRecord... rules) {
    GrammarRules res = new GrammarRules();
    GrammarRuleRecord r0 = new GrammarRuleRecord();
    r0.setRuleNumber(0);
    TreeSet<Integer> ids = new TreeSet<Integer>();
    for (GrammarRuleRecord r : rules) {
      ids.add(r.getRuleNumber());
    }
    StringBuilder r0String = new StringBuilder();
    for (int id : ids) {
      r0String.append(r0String.length() == 0 ? "R" : " R").append(id);
    }
    r0.setRuleString(r0String.toString());
    res.addRule(r0);
    for (int i = 0; i < rules.length; i++) {
      res.addRule(rules[reversed ? rules.length - 1 - i : i]);
    }
    return res;
  }

  private static String prunedIds(int seriesLength, GrammarRules rules) {
    TreeSet<Integer> ids = new TreeSet<Integer>();
    for (GrammarRuleRecord r : RulePrunerFactory.performPruning(new double[seriesLength], rules)) {
      ids.add(r.getRuleNumber());
    }
    return ids.toString();
  }

  /**
   * R1 (delta 6/4) and R2 (4 new points) are taken. R3 covers exactly R1's points and adds
   * nothing: the 2.1.1 loop still took it, since points 10 to 19 stay uncovered, and dropped R1 for
   * it ([0, 2, 3]). Now R3 is not taken: swapping it in would drop only one rule.
   */
  @Test
  public void testZeroGainRuleIsNotTaken() {
    GrammarRules rules = grammar(false, rule(1, "a b", 0, 6), rule(2, "c d", 5, 10),
        rule(3, "a b c d e f g h i j k l", 0, 6));
    assertEquals("[0, 1, 2]", prunedIds(20, rules));
  }

  /**
   * R3 covers [0, 10), what R1 and R2 cover together, but its long expansion gives it the smallest
   * delta, so greedy selection takes R1 and R2. Swapping R3 in drops both. On a series of 10
   * points the cover is complete after R2, and the 2.1.1 loop stopped there with [0, 1, 2].
   */
  @Test
  public void testSwapOneRuleForTwo() {
    for (int n : new int[] { 10, 20 }) {
      for (boolean reversed : new boolean[] { false, true }) {
        GrammarRules rules = grammar(reversed, rule(1, "a b", 0, 6), rule(2, "c d", 5, 10),
            rule(3, "a b c d e f g h i j k l", 0, 10));
        assertEquals("n " + n, "[0, 3]", prunedIds(n, rules));
      }
    }
  }

  /**
   * Greedy selection takes R17 [0, 4), then R2 [2, 6), then R3 ([0, 2), [4, 6) and [10, 12)). Now
   * R17 and R2 are each redundant, but not both: R3 and either one cover the other. The chosen
   * rules are checked in ascending rule number, so R2 goes. Checked in insertion order, or in
   * HashSet order (17 falls in bucket 1, before 2), R17 would go and [0, 2, 3] would remain. No
   * swap applies afterwards.
   */
  @Test
  public void testGreedyDropsInRuleNumberOrder() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(17, "a b", 0, 4), rule(2, "c d e", 2, 6),
          rule(3, "x y z w", new int[] { 0, 2, 4, 6, 10, 12 }));
      assertEquals("[0, 3, 17]", prunedIds(12, rules));
    }
  }

  /**
   * ecg0606 (2,299 points), Sequitur, window 100, PAA 4, alphabet 4, threshold 0.01: with EXACT
   * and with NONE the rules cover the series completely. With EXACT, pruning keeps [0, 1, 46, 60]
   * since Sequitur lists a rule's occurrences inside other rules (ruling 23); before, it kept
   * [0, 1, 17, 43, 46]. The rest of this note describes the grammar before ruling 23: with EXACT
   * the swap step found no swap, and the 2.1.1 loop kept the same rules (before the #37 fix it
   * kept [0, 17, 43, 46, 50, 55, 58]). With NONE the 2.1.1 loop keeps [0, 1, 46, 75, 178]; the
   * swap step leaves three rules with the same coverage.
   */
  @Test
  public void testPinnedEcg0606() throws Exception {
    double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);
    NumerosityReductionStrategy[] strategies = { NumerosityReductionStrategy.EXACT,
        NumerosityReductionStrategy.NONE };
    String[] expected = { "[0, 1, 46, 60]", "[0, 1, 78, 178]" };
    for (int i = 0; i < strategies.length; i++) {
      GrammarRules rules = SequiturFactory.series2SequiturRules(series, 100, 4, 4, strategies[i],
          0.01);
      TreeSet<Integer> ids = new TreeSet<Integer>();
      GrammarRules pruned = RulePrunerFactory.performPruning(series, rules);
      for (GrammarRuleRecord r : pruned) {
        ids.add(r.getRuleNumber());
      }
      assertEquals(strategies[i].toString(), expected[i], ids.toString());
      boolean[] cover = RulePrunerFactory.updateRanges(new boolean[series.length], pruned);
      assertEquals(1.0, RulePrunerFactory.computeCover(cover), 0.0);
    }
  }

  /**
   * GrammarViz's TestGrammarReductor golden (RulePruner.sample on ecg0606, Sequitur, window 100,
   * PAA 5, alphabet 4, EXACT, 0.01): 70 rules, 5 after pruning (R0 included; [0, 1, 6, 16, 63]),
   * covering 2,296 of the 2,299 points as all rules do; points 0 to 2 belong to no rule since the
   * #37 fix. Before ruling 23 (Sequitur occurrences inside other rules) 6 remained,
   * [0, 1, 5, 6, 16, 63]; then the 2.1.1 loop kept 7 (before #37: 8, full coverage) and the swap
   * step replaced R11 and R15 by R16.
   */
  @Test
  public void testGrammarVizGoldenPinned() throws Exception {
    double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);
    SampledPoint p = new RulePruner(series).sample(100, 5, 4, GIAlgorithm.SEQUITUR,
        NumerosityReductionStrategy.EXACT, 0.01);
    assertEquals(70, p.getGrammarRules());
    assertEquals(5, p.getPrunedRules());
    assertEquals(2296.0 / 2299, p.getCoverage(), 0.0);
  }

  /**
   * The same call with RePair: 81 rules, 5 after pruning (R0 included), covering 2,296 of the
   * 2,299 points as all rules do. RulePruner.sample runs the swap step too; without it 10 rules
   * remain.
   */
  @Test
  public void testRePairSamplePinned() throws Exception {
    double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);
    SampledPoint p = new RulePruner(series).sample(100, 5, 4, GIAlgorithm.REPAIR,
        NumerosityReductionStrategy.EXACT, 0.01);
    assertEquals(81, p.getGrammarRules());
    assertEquals(5, p.getPrunedRules());
    assertEquals(2296.0 / 2299, p.getCoverage(), 0.0);
  }

  /**
   * R1 [0, 4), R2 [4, 8) and R3 [8, 12) are chosen. Swapping in R4 [0, 4) would drop only R1, so
   * it is undone, and R1's counts must come back: R5 [0, 8) then replaces R1 and R2.
   */
  @Test
  public void testUndoneSwapRestoresCounts() {
    GrammarRules rules = grammar(false, rule(1, "a b", 0, 4), rule(2, "c d e", 4, 8),
        rule(3, "f g h i", 8, 12), rule(4, "p q r s t u v w x y z", 0, 4),
        rule(5, "a b c d e f g h i j k l", 0, 8));
    assertEquals("[0, 3, 5]", prunedIds(12, rules));
  }

  private static final String LONG = "p q r s t u v w x y z p q r s t u v w x y z p q r s t u v w";

  /**
   * Greedy selection takes R1 [2, 6), R2 [0, 3) and R3 [6, 9). Swapping in R4 ([0, 2) and [3, 9))
   * makes each of them redundant, but not both R1 and R2, which alone cover point 2. The smallest
   * go first: R2 (3 points), R3 (3), then R1 (4) stays, giving [0, 1, 4]. Dropped in rule number
   * order, or largest first, R1 would go and R2 would stay ([0, 2, 4]).
   */
  @Test
  public void testSwapDropsSmallestFirst() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "c d", 2, 6), rule(2, "a b", 0, 3),
          rule(3, "e f", 6, 9), rule(4, LONG, new int[] { 0, 2, 3, 9 }));
      assertEquals("[0, 1, 4]", prunedIds(9, rules));
    }
  }

  /**
   * Greedy selection takes R1 ([0, 1), [4, 8)), R2 ([1, 2), [8, 12)), R3 ([2, 3), [12, 16)) and
   * R4 [0, 4). R5 [3, 16) is tried first and could drop only R4. R6 [8, 16) then replaces R2 and
   * R3. On the second pass R5 replaces R1 and R6, so [0, 4, 5] remains; one pass stops at
   * [0, 1, 4, 6].
   */
  @Test
  public void testSwapRepeatsUntilNoSwapApplies() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a b", new int[] { 0, 1, 4, 8 }),
          rule(2, "c d", new int[] { 1, 2, 8, 12 }), rule(3, "e f", new int[] { 2, 3, 12, 16 }),
          rule(4, "g h", 0, 4), rule(5, LONG, 3, 16), rule(6, LONG, 8, 16));
      assertEquals("[0, 4, 5]", prunedIds(16, rules));
    }
  }

  /**
   * R1 [0, 4) and R2 [2, 6) tie at delta 1. The lower number wins: greedy selection takes R1, then
   * R3 [4, 6), and R4 [0, 2) adds nothing ([0, 1, 3]). Taking R2 first would lead to R4 and
   * [0, 2, 4]. No swap applies to either.
   */
  @Test
  public void testGreedyTieGoesToLowestRuleNumber() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a b", 0, 4), rule(2, "c d", 2, 6),
          rule(3, "e f", 4, 6), rule(4, "g h", 0, 2));
      assertEquals("[0, 1, 3]", prunedIds(6, rules));
    }
  }

  /**
   * Greedy selection takes R3 [5, 9), R1 [0, 3) and R2 [2, 5). Swapping in R4 ([0, 2) and [3, 9))
   * makes each of them redundant, but not both R1 and R2, which alone cover point 2. R1 and R2
   * cover 3 points each, so the lower number goes first: R1 and R3 are dropped and [0, 2, 4]
   * remains. With the tie sent to the higher number, R2 would go and [0, 1, 4] would remain.
   */
  @Test
  public void testSwapDropTieGoesToLowerRuleNumber() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a b", 0, 3), rule(2, "c d e", 2, 5),
          rule(3, "e f", 5, 9), rule(4, LONG, new int[] { 0, 2, 3, 9 }));
      assertEquals("[0, 2, 4]", prunedIds(9, rules));
    }
  }

  /**
   * The grammar of testSwapRepeatsUntilNoSwapApplies plus R7 [4, 16). After R6 replaces R2 and R3,
   * the pass goes on to R7, which replaces R1 and R6: [0, 4, 7]. R5 can then drop only R7, so it
   * stays out. A pass that restarted after each swap would try R5 first and end with [0, 4, 5].
   */
  @Test
  public void testSwapPassContinuesAfterSwap() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a b", new int[] { 0, 1, 4, 8 }),
          rule(2, "c d", new int[] { 1, 2, 8, 12 }), rule(3, "e f", new int[] { 2, 3, 12, 16 }),
          rule(4, "g h", 0, 4), rule(5, LONG, 3, 16), rule(6, LONG, 8, 16), rule(7, LONG, 4, 16));
      assertEquals("[0, 4, 7]", prunedIds(16, rules));
    }
  }

  /**
   * Greedy selection takes R2 [0, 3), R3 [6, 7), R5 ([1, 2), [4, 6)) and R6 ([0, 1), [3, 5)). The
   * first pass swaps R1 ([2, 4), [4, 7)) in for R3 and R2. R2 is tried again later in the same
   * pass and replaces R5 and R6: [0, 1, 2]. A swap step that skips rules dropped earlier, or tries
   * only the rules unchosen when the pass starts, reaches R4 [0, 2) first, which replaces R5 and R6
   * instead: [0, 1, 4].
   */
  @Test
  public void testSwapRetriesRuleDroppedEarlierInPass() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a b", new int[] { 2, 4, 4, 7 }),
          rule(2, "a", 0, 3), rule(3, "b", 6, 7), rule(4, "c", 0, 2),
          rule(5, "d", new int[] { 1, 2, 4, 6 }), rule(6, "e", new int[] { 0, 1, 3, 5 }));
      assertEquals("[0, 1, 2]", prunedIds(7, rules));
    }
  }

  /**
   * Greedy selection takes R1 [1, 3) (delta 2/2, tied with R2 and R4, lowest number), then R2
   * [2, 4) ((1/2)/2, tied with R4 and above R3's 3/13), then R4 [0, 2) ((1/2)/2), which leaves R1
   * covered by R2 and R4, so R1 is dropped. R3 ([0, 1), [3, 5)) then covers point 4: {2, 3, 4}.
   * The swap step tries R1 again, which frees R2 and R4: [0, 1, 3]. A swap step that skips rules
   * the greedy step dropped never tries R1 and keeps [0, 2, 3, 4]. R3's string has 11 characters;
   * with 9 or fewer its delta, 3/11 or more, beats R2's and the greedy order changes.
   */
  @Test
  public void testSwapRetriesRuleDroppedByGreedyStep() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a", 1, 3), rule(2, "b", 2, 4),
          rule(3, "c d e f g h", new int[] { 0, 1, 3, 5 }), rule(4, "d", 0, 2));
      assertEquals("[0, 1, 3]", prunedIds(5, rules));
    }
  }

  /**
   * Greedy selection takes R2 ([2, 4), [3, 4)), R1 [0, 1) and R4 [1, 3). Swapping in R3 ([0, 2),
   * [3, 4)) makes each of them redundant, but not both R2 and R4, which alone cover point 2. R2's
   * intervals share point 3, so by the sum of interval lengths R2 covers 3 points and goes last,
   * after R1 (1) and R4 (2): R1 and R4 are dropped and [0, 2, 3] remains. Counting distinct points,
   * R2 (2) would tie with R4, go first by rule number, and leave [0, 3, 4].
   */
  @Test
  public void testSwapDropOrderCountsSharedPointsTwice() {
    for (boolean reversed : new boolean[] { false, true }) {
      GrammarRules rules = grammar(reversed, rule(1, "a", 0, 1),
          rule(2, "b", new int[] { 2, 4, 3, 4 }), rule(3, "c", new int[] { 0, 2, 3, 4 }),
          rule(4, "d", 1, 3));
      assertEquals("[0, 2, 3]", prunedIds(4, rules));
    }
  }

  /**
   * Pruning keeps every point the grammar covers: on seeded random walks, with both algorithms and
   * all three numerosity reductions, the pruned rules cover exactly the points all rules cover.
   */
  @Test
  public void testPrunedCoverEqualsAllRulesCover() throws Exception {
    for (long seed : new long[] { 7000, 7001, 7002, 7003 }) {
      double[] series = walk(seed, 1000);
      for (int[] wpa : SAX_PARAMETERS) {
        for (NumerosityReductionStrategy nr : NumerosityReductionStrategy.values()) {
          for (GIAlgorithm algorithm : GIAlgorithm.values()) {
            GrammarRules rules = buildGrammar(series, wpa[0], wpa[1], wpa[2], nr, algorithm);
            boolean[] all = RulePrunerFactory.updateRanges(new boolean[series.length], rules);
            boolean[] pruned = RulePrunerFactory.updateRanges(new boolean[series.length],
                RulePrunerFactory.performPruning(series, rules));
            assertArrayEquals(seed + " " + Arrays.toString(wpa) + " " + nr + " " + algorithm, all,
                pruned);
          }
        }
      }
    }
  }

  /** Window, PAA and alphabet sizes. */
  private static final int[][] SAX_PARAMETERS = { { 30, 4, 4 }, { 60, 4, 4 }, { 100, 4, 4 },
      { 30, 6, 3 }, { 60, 3, 7 } };

  private static double[] walk(long seed, int n) {
    Random r = new Random(seed);
    double[] series = new double[n];
    double x = 0;
    for (int i = 0; i < n; i++) {
      x += r.nextGaussian();
      series[i] = x;
    }
    return series;
  }

  /** Builds a grammar the way RulePruner.sample does. */
  private static GrammarRules buildGrammar(double[] series, int window, int paa, int alphabet,
      NumerosityReductionStrategy nr, GIAlgorithm algorithm) throws Exception {
    SAXRecords sax = new SAXProcessor().ts2saxViaWindow(series, window, paa,
        new NormalAlphabet().getCuts(alphabet), nr, 0.01);
    sax.buildIndex();
    if (GIAlgorithm.SEQUITUR.equals(algorithm)) {
      SAXRule r = SequiturFactory.runSequitur(sax.getSAXString(" "));
      GrammarRules rules = r.toGrammarRulesData();
      SequiturFactory.updateRuleIntervals(rules, sax, true, series, window, paa);
      return rules;
    }
    RePairGrammar grammar = RePairFactory.buildGrammar(sax.getSAXString(" "));
    grammar.expandRules();
    grammar.buildIntervals(sax, series, window);
    return grammar.toGrammarRulesData();
  }

}
