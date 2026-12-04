package net.seninp.gi.rulepruner;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.TreeSet;
import org.junit.Test;
import net.seninp.gi.GIAlgorithm;
import net.seninp.gi.logic.GrammarRuleRecord;
import net.seninp.gi.logic.GrammarRules;
import net.seninp.gi.logic.RuleInterval;
import net.seninp.gi.sequitur.SequiturFactory;
import net.seninp.jmotif.sax.NumerosityReductionStrategy;
import net.seninp.jmotif.sax.TSProcessor;

/**
 * Greedy pruning stops when no rule covers a new point, then swaps one unchosen rule in for two or
 * more chosen ones while coverage stays the same (GI-6).
 */
public class TestRulePruningSwap {

  private static GrammarRuleRecord rule(int id, String str, int start, int end) {
    GrammarRuleRecord r = new GrammarRuleRecord();
    r.setRuleNumber(id);
    r.setRuleString(str);
    r.setExpandedRuleString(str);
    ArrayList<RuleInterval> intervals = new ArrayList<RuleInterval>();
    intervals.add(new RuleInterval(start, end));
    r.setRuleIntervals(intervals);
    r.setOccurrences(new int[] { start });
    return r;
  }

  private static GrammarRules grammar(boolean reversed, GrammarRuleRecord... rules) {
    GrammarRules res = new GrammarRules();
    GrammarRuleRecord r0 = new GrammarRuleRecord();
    r0.setRuleNumber(0);
    r0.setRuleString("R1 R2 R3");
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
   * ecg0606 (2,299 points), Sequitur, window 100, PAA 4, alphabet 4, EXACT, threshold 0.01: the
   * rules cover the series completely. The 2.1.1 loop kept [0, 17, 43, 46, 50, 55, 58]; the swap
   * step leaves four rules with the same coverage.
   */
  @Test
  public void testPinnedEcg0606() throws Exception {
    double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);
    GrammarRules rules = SequiturFactory.series2SequiturRules(series, 100, 4, 4,
        NumerosityReductionStrategy.EXACT, 0.01);
    TreeSet<Integer> ids = new TreeSet<Integer>();
    GrammarRules pruned = RulePrunerFactory.performPruning(series, rules);
    for (GrammarRuleRecord r : pruned) {
      ids.add(r.getRuleNumber());
    }
    assertEquals("[0, 1, 17, 43, 46]", ids.toString());
    boolean[] cover = RulePrunerFactory.updateRanges(new boolean[series.length], pruned);
    assertEquals(1.0, RulePrunerFactory.computeCover(cover), 0.0);
  }

  /**
   * GrammarViz's TestGrammarReductor golden (RulePruner.sample on ecg0606, Sequitur, window 100,
   * PAA 5, alphabet 4, EXACT, 0.01): 70 rules, 8 after pruning (R0 included), full coverage. The
   * swap step finds no swap there, so the golden holds.
   */
  @Test
  public void testGrammarVizGoldenUnchanged() throws Exception {
    double[] series = TSProcessor.readFileColumn("src/resources/test-data/ecg0606.txt", 0, 0);
    SampledPoint p = new RulePruner(series).sample(100, 5, 4, GIAlgorithm.SEQUITUR,
        NumerosityReductionStrategy.EXACT, 0.01);
    assertEquals(70, p.getGrammarRules());
    assertEquals(8, p.getPrunedRules());
    assertEquals(1.0, p.getCoverage(), 0.0);
  }

}
